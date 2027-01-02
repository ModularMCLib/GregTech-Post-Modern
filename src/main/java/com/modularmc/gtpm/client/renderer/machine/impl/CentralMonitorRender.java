package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.capability.IMonitorComponent;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.client.renderer.monitor.IMonitorRenderer;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

public class CentralMonitorRender extends DynamicRender<CentralMonitorMachine, CentralMonitorRender>
        implements IMachineRendererModel<CentralMonitorMachine> {

    private static final MapCodec<CentralMonitorRender> MODEL = MapCodec.unit(CentralMonitorRender::new);
    public static final Codec<CentralMonitorRender> CODEC = MODEL.codec();
    public static final DynamicRenderType<CentralMonitorMachine, CentralMonitorRender> TYPE = new DynamicRenderType<>(MODEL);

    static {
        FieldCodecs.register(CentralMonitorRender.class, CODEC);
    }

    private static final float SCREEN_OFFSET_Z = 0.01f;

    @Override
    public DynamicRenderType<CentralMonitorMachine, CentralMonitorRender> getType() {
        return TYPE;
    }

    @Override
    public @Nullable ModelSubmission extract(CentralMonitorMachine machine, float partialTick) {
        if (!machine.getWorkLogic().isActive()) return null;
        var layers = new ObjectArrayList<ModelSubmission>();
        for (MonitorGroup group : machine.getMonitorGroups()) {
            ItemStack stack = group.getItemStackHandler().getResource(0).toStack();
            var layer = IMonitorRenderer.modules(stack, machine, group, partialTick);
            if (layer != null) layers.add(layer);
        }
        var contents = ModelSubmission.sequence(layers);
        if (contents == null) return null;
        var front = machine.getFrontFacing();
        var up = machine.getUpwardsFacing();
        float x = -machine.getRightDist() - .5f;
        float y = -machine.getUpDist() - .5f;
        return (pose, collector, light, overlay) -> {
            pose.pushPose();
            RenderUtil.moveToFace(pose, .5f, .5f, .5f, front);
            RenderUtil.rotateToFace(pose, front, up);
            pose.translate(x, y, SCREEN_OFFSET_Z);
            contents.submit(pose, collector, light, overlay);
            pose.popPose();
        };
    }

    @Override
    public boolean shouldRenderOffScreen(CentralMonitorMachine machine) {
        return true;
    }

    @Override
    public boolean shouldRender(CentralMonitorMachine machine, Vec3 cameraPos) {
        return machine.isFormed();
    }

    @Override
    public AABB getRenderBoundingBox(CentralMonitorMachine machine) {
        BlockPos pos = machine.getBlockPos();
        int minX = pos.getX() - 1;
        int minY = pos.getY() - 1;
        int minZ = pos.getZ() - 1;
        int maxX = pos.getX() + 1;
        int maxY = pos.getY() + 1;
        int maxZ = pos.getZ() + 1;

        for (int row = 0; row <= machine.getUpDist() + machine.getDownDist(); row++) {
            for (int col = 0; col <= machine.getLeftDist() + machine.getRightDist(); col++) {
                IMonitorComponent component = machine.getComponent(row, col);
                if (component != null && component.isMonitor()) {
                    BlockPos componentPos = component.getBlockPos();
                    minX = Math.min(minX, componentPos.getX());
                    minY = Math.min(minY, componentPos.getY());
                    minZ = Math.min(minZ, componentPos.getZ());
                    maxX = Math.max(maxX, componentPos.getX());
                    maxY = Math.max(maxY, componentPos.getY());
                    maxZ = Math.max(maxZ, componentPos.getZ());
                }
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1.0, maxY + 1.0, maxZ + 1.0);
    }
}
