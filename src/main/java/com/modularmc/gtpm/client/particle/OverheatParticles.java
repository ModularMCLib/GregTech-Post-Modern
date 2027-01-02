package com.modularmc.gtpm.client.particle;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.CollectBloomEvent;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.LodSelector;
import com.modularmc.gtpm.common.blockentity.CableBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;

/** 客户端持续跟踪过热线缆。每刻的生成上限只限制装饰性烟雾。 */
@UtilityClass
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public class OverheatParticles {

    private static final EmissionStyle EMISSION = new EmissionStyle(VertexFormat.Mode.QUADS, false);
    private static final int SMOKE_PER_TICK = 64;
    private static final int MAX_VISIBLE = 6000;
    private static final Long2ObjectLinkedOpenHashMap<GTOverheatParticle> HOT = new Long2ObjectLinkedOpenHashMap<>();

    private static final EnumMap<LodSelector.Level, ObjectArrayList<GTOverheatParticle>> VISIBLE = new EnumMap<>(
            LodSelector.Level.class);

    static {
        for (var detail : LodSelector.Level.values()) {
            if (detail != LodSelector.Level.CULLED) VISIBLE.put(detail, new ObjectArrayList<>());
        }
    }

    public static void update(CableBlockEntity cable) {
        if (cable.getLevel() != Minecraft.getInstance().level || cable.isRemoved()) return;
        long key = cable.getBlockPos().asLong();
        var effect = HOT.get(key);
        if (cable.getTemperature() <= CableBlockEntity.getDefaultTemp() ||
                cable.getTemperature() > CableBlockEntity.meltTemp) {
            if (effect != null && effect.getBlockEntity() == cable) HOT.remove(key);
        } else if (effect == null || effect.getBlockEntity() != cable) {
            HOT.put(key, new GTOverheatParticle(cable));
        } else {
            effect.updateTemperature();
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (client.isPaused() || HOT.isEmpty()) return;
        int smoke = 0;
        var iterator = HOT.values().iterator();
        while (iterator.hasNext()) {
            var effect = iterator.next();
            var cable = effect.getBlockEntity();
            if (cable.isRemoved() || cable.getLevel() != client.level) {
                iterator.remove();
                continue;
            }
            effect.updateShape();
            if (smoke < SMOKE_PER_TICK && effect.emitSmoke()) smoke++;
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level && level.isClientSide()) {
            HOT.values().removeIf(effect -> effect.getBlockEntity().getLevel() == level);
        }
    }

    @SubscribeEvent
    public static void render(CollectBloomEvent collection) {
        if (HOT.isEmpty()) return;
        var event = collection.getStage();
        var projection = collection.getProjection();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var camera = event.getLevelRenderState().cameraRenderState;
        var level = Minecraft.getInstance().level;
        var stack = event.getPoseStack();
        stack.pushPose();
        try {
            stack.translate(-camera.pos.x, -camera.pos.y, -camera.pos.z);
            // 优先绘制大面积的过热警示，档内保持加入顺序。预算耗尽不影响温度、形状和生命周期。
            for (var effect : HOT.values()) {
                var cable = effect.getBlockEntity();
                if (cable.isRemoved() || cable.getLevel() != level) continue;
                var detail = effect.visibility(camera.cullFrustum, projection);
                if (detail == LodSelector.Level.CULLED) continue;
                var group = VISIBLE.get(detail);
                if (group.size() < MAX_VISIBLE) group.add(effect);
            }
            int remaining = MAX_VISIBLE;
            @Nullable
            VertexConsumer vertices = null;
            for (var group : VISIBLE.values()) {
                if (group.isEmpty()) continue;
                if (vertices == null) {
                    vertices = collection.getBloom().mirror(buffers.getBuffer(GTRenderTypes.HOT_CABLE), EMISSION);
                }
                for (var effect : group) {
                    effect.draw(stack, vertices);
                    if (--remaining == 0) return;
                }
            }
        } finally {
            for (var group : VISIBLE.values()) group.clear();
            stack.popPose();
            buffers.endBatch(GTRenderTypes.HOT_CABLE);
        }
    }
}
