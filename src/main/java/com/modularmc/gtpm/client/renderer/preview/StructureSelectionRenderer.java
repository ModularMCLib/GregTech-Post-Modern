package com.modularmc.gtpm.client.renderer.preview;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Render only the current held selection. The provisional second corner follows the player's crosshair. */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class StructureSelectionRenderer {

    private static @Nullable SyncFieldData lastData;
    private static StructureExporterBehavior.@Nullable Selection selection;

    private StructureSelectionRenderer() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.screen != null || client.options.hideGui) return;
        var stack = player.getMainHandItem();
        if (!stack.is(GTItems.STRUCTURE_EXPORTER.get())) stack = player.getOffhandItem();
        if (!stack.is(GTItems.STRUCTURE_EXPORTER.get())) return;
        var data = stack.get(GTDataComponents.ITEM_DATA);
        if (data != lastData) {
            var state = (StructureExporterBehavior) ItemSyncHolder.create(stack, player.registryAccess());
            selection = state.selection();
            lastData = data;
        }
        var region = selection;
        if (region == null || region.first() == null ||
                !player.level().dimension().location().equals(region.dimension()))
            return;
        var end = region.second();
        if (end == null) {
            end = client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ?
                    hit.getBlockPos() : region.first();
        }
        var bounds = AABB.encapsulatingFullBlocks(region.first(), end);
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        try {
            pose.translate(-camera.x, -camera.y, -camera.z);
            LevelRenderer.renderLineBox(pose, lines, bounds.inflate(0.005), 0.15f, 0.85f, 1, 1);
            LevelRenderer.renderLineBox(pose, lines, new AABB(region.first()).inflate(0.01), 0.3f, 1, 0.35f, 1);
            LevelRenderer.renderLineBox(pose, lines, new AABB(end).inflate(0.01), 1, 0.72f, 0.15f, 1);
            if (region.controller() != null && bounds.contains(region.controller().getCenter())) {
                LevelRenderer.renderLineBox(pose, lines, new AABB(region.controller()).inflate(0.015), 1, 1, 1, 1);
            }
        } finally {
            pose.popPose();
        }
        buffers.endBatch(RenderType.lines());
    }
}
