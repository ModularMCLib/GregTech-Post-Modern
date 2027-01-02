package com.modularmc.gtpm.api.capability;

import com.modularmc.gtpm.api.computation.ComputationPort;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.common.data.GTAttachmentTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GTCapabilityHelper {

    @Nullable
    public static IElectricItem getElectricItem(ItemStack itemStack) {
        return itemStack.getCapability(GTCapability.CAPABILITY_ELECTRIC_ITEM);
    }

    @Nullable
    public static EnergyHandler getForgeEnergyItem(ItemStack itemStack) {
        return itemStack.isEmpty() ? null : ItemAccess.forStack(itemStack).getCapability(Capabilities.Energy.ITEM);
    }

    @Nullable
    public static ResourceHandler<ItemResource> getItemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(Capabilities.Item.BLOCK, pos, side);
    }

    @Nullable
    public static ResourceHandler<FluidResource> getFluidHandler(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
    }

    @Nullable
    public static IEnergyContainer getEnergyContainer(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_ENERGY_CONTAINER, pos, side);
    }

    @Nullable
    public static IEnergyInfoProvider getEnergyInfoProvider(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_ENERGY_INFO_PROVIDER, pos, side);
    }

    @Nullable
    public static ICoverable getCoverable(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_COVERABLE, pos, side);
    }

    @Nullable
    public static IWorkable getWorkable(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_WORKABLE, pos, side);
    }

    @Nullable
    public static IControllable getControllable(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_CONTROLLABLE, pos, side);
    }

    @Nullable
    public static RecipeLogic getRecipeLogic(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_RECIPE_LOGIC, pos, side);
    }

    @Nullable
    public static EnergyHandler getForgeEnergy(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(Capabilities.Energy.BLOCK, pos, side);
    }

    @Nullable
    public static IMaintenanceMachine getMaintenanceMachine(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_MAINTENANCE_MACHINE, pos, side);
    }

    @Nullable
    public static ILaserContainer getLaser(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_LASER, pos, side);
    }

    @Nullable
    public static IOpticalComputationProvider getOpticalComputationProvider(Level level, BlockPos pos,
                                                                            @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_COMPUTATION_PROVIDER, pos, side);
    }

    @Nullable
    public static ComputationPort getComputationPort(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_COMPUTATION_PORT, pos, side);
    }

    @Nullable
    public static IDataAccessMachine getDataAccess(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_DATA_ACCESS, pos, side);
    }

    @Nullable
    public static IHazardParticleContainer getHazardContainer(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_HAZARD_CONTAINER, pos, side);
    }

    public static IMedicalConditionTracker getMedicalConditionTracker(@NotNull Player entity) {
        return entity.getData(GTAttachmentTypes.MEDICAL_CONDITION_TRACKER);
    }

    @Nullable
    public static IMonitorComponent getMonitorComponent(Level level, BlockPos pos, @Nullable Direction side) {
        return level.getCapability(GTCapability.CAPABILITY_MONITOR_COMPONENT, pos, side);
    }
}
