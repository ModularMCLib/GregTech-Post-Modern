package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.capability.IMonitorComponent;
import com.modularmc.gtpm.api.item.ComponentItem;
import com.modularmc.gtpm.api.item.component.IItemComponent;
import com.modularmc.gtpm.api.item.component.IMonitorModuleItem;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

public class CentralMonitorRender extends DynamicRender<CentralMonitorMachine, CentralMonitorRender> {

    // spotless:off
    public static final Codec<CentralMonitorRender> CODEC = Codec.unit(CentralMonitorRender::new);

    static {
        FieldCodecs.register(CentralMonitorRender.class, CODEC);
    }
    public static final DynamicRenderType<CentralMonitorMachine, CentralMonitorRender> TYPE = new DynamicRenderType<CentralMonitorMachine, CentralMonitorRender>(MapCodec.unit(CentralMonitorRender::new));
    // spotless:on
    private static final float SCREEN_OFFSET_Z = 0.01f;

    public CentralMonitorRender() {}

    @Override
    public DynamicRenderType<CentralMonitorMachine, CentralMonitorRender> getType() {
        return TYPE;
    }

    @Override
    public void render(CentralMonitorMachine machine, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        poseStack.pushPose();
        RenderUtil.moveToFace(poseStack, 0.5f, 0.5f, 0.5f, machine.getFrontFacing());
        RenderUtil.rotateToFace(poseStack, machine.getFrontFacing(), machine.getUpwardsFacing());
        poseStack.translate(-machine.getRightDist() - 0.5f, -machine.getUpDist() - 0.5f, SCREEN_OFFSET_Z);

        if (machine.getWorkLogic().isActive()) {
            for (MonitorGroup group : machine.getMonitorGroups()) {
                ItemStack itemStack = group.getItemStackHandler().getStackInSlot(0);
                if (!(itemStack.getItem() instanceof ComponentItem item)) {
                    continue;
                }
                for (IItemComponent component : item.getComponents()) {
                    if (!(component instanceof IMonitorModuleItem module)) {
                        continue;
                    }
                    poseStack.pushPose();
                    module.getRenderer(group.getItemStackHandler().getStackInSlot(0))
                            .render(machine, group, partialTick, poseStack, buffer, packedLight, packedOverlay);
                    poseStack.popPose();
                }
            }
        }
        poseStack.popPose();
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
