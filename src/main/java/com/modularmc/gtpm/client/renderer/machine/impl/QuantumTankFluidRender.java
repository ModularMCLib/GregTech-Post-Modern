package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.item.datacomponents.LargeFluidContent;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.client.util.RenderBufferHelper;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.CreativeTankMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

import static com.modularmc.gtpm.common.machine.storage.QuantumTankMachine.TANK_CAPACITY;

public class QuantumTankFluidRender extends DynamicRender<QuantumTankMachine, QuantumTankFluidRender>
        implements IMachineRendererModel<QuantumTankMachine> {

    // spotless:off
    public static final MapCodec<QuantumTankFluidRender> CODEC = MapCodec.unit(QuantumTankFluidRender::new);
    public static final DynamicRenderType<QuantumTankMachine, QuantumTankFluidRender> TYPE = new DynamicRenderType<>(QuantumTankFluidRender.CODEC);
    // spotless:on

    private static final float MIN = 0.16f;
    private static final float MAX = 0.84f;

    @Override
    public DynamicRenderType<QuantumTankMachine, QuantumTankFluidRender> getType() {
        return TYPE;
    }

    @Override
    public @Nullable ModelSubmission extractItem(ItemStack stack, ItemDisplayContext displayContext) {
        LargeFluidContent content = stack.get(GTDataComponents.LARGE_FLUID_CONTENT);
        if (content == null || content.stored().isEmpty()) return null;
        long amount = content.amount() == 0 ? content.stored().getAmount() : content.amount();
        long capacity = stack.getItem() instanceof MetaMachineItem machine ?
                TANK_CAPACITY.getLong(machine.getDefinition()) : 0;
        return tank(Direction.NORTH, Direction.NORTH, content.stored(), amount, capacity,
                stack.is(GTMachines.CREATIVE_FLUID.getItem()));
    }

    @Override
    public @Nullable ModelSubmission extract(QuantumTankMachine machine, float partialTick) {
        var fluid = machine.getStored();
        if (fluid.isEmpty()) fluid = machine.getLockedFluid();
        if (fluid.isEmpty()) return null;
        return tank(machine.getFrontFacing(), machine.getUpwardsFacing(), fluid, machine.getStoredAmount(),
                machine.getMaxAmount(), machine instanceof CreativeTankMachine);
    }

    private static ModelSubmission tank(Direction frontFacing, Direction up, FluidStack fluid,
                                        long storedAmount, long maxAmount, boolean isCreative) {
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.getFluid().defaultFluidState());
        var sprite = model.stillMaterial().sprite();
        var tint = model.fluidTintSource();
        int color = tint == null ? -1 : tint.colorAsStack(fluid) | 0xff000000;
        var sidesToRender = EnumSet.of(frontFacing);
        boolean gas = fluid.getFluid().getFluidType().isLighterThanAir();
        float percentFull = isCreative || maxAmount <= storedAmount ? 1f : (float) storedAmount / maxAmount;

        float maxTop = gas ? MAX : MIN + percentFull * (MAX - MIN);
        float minBot = gas ? MIN + (1 - percentFull) * (MAX - MIN) : MIN;
        float minY, maxY, minZ, maxZ;
        if (frontFacing.getAxis() == Direction.Axis.Y) {
            minY = MIN;
            maxY = MAX;
            if (frontFacing == Direction.UP) {
                minZ = minBot;
                maxZ = maxTop;
                // the output is already rotated in the pose stack, so we don't need to rotate it again here
                sidesToRender.add(gas ? Direction.SOUTH : Direction.NORTH);
            } else {
                // -z is top
                minZ = 1 - maxTop;
                maxZ = 1 - minBot;
                // the output is already rotated in the pose stack, so we don't need to rotate it again here
                sidesToRender.add(gas ? Direction.NORTH : Direction.SOUTH);
            }
        } else {
            minY = minBot;
            maxY = maxTop;
            minZ = MIN;
            maxZ = MAX;

            sidesToRender.add(gas ? Direction.DOWN : Direction.UP);
        }
        return QuantumChestItemRender.storage(frontFacing, up, storedAmount, isCreative, (pose, collector, light, overlay) ->
                collector.submitCustomGeometry(pose, Sheets.translucentBlockSheet(), (matrix, vertices) ->
                        RenderBufferHelper.renderCube(vertices, matrix, sidesToRender, color, LightCoordsUtil.FULL_BRIGHT,
                                sprite, MIN, minY, minZ, MAX, maxY, maxZ)));
    }
}
