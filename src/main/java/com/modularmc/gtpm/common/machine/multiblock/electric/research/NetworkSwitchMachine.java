package com.modularmc.gtpm.common.machine.multiblock.electric.research;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.gui.fancy.TooltipsPanel;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;
import com.modularmc.gtpm.common.machine.multiblock.part.OpticalComputationHatchMachine;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public class NetworkSwitchMachine extends WorkableElectricMultiblockMachine {

    public static final int EUT_PER_HATCH = GTValues.VA[GTValues.IV];

    private int energyUsage = 0;
    private boolean computationBridgeActive;

    @Nullable
    protected TickableSubscription tickSubs;

    public NetworkSwitchMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    protected int calculateEnergyUsage() {
        int receivers = 0;
        int transmitters = 0;
        for (var part : this.getParts()) {
            var block = part.self().getBlockState().getBlock();
            if (PartAbility.COMPUTATION_DATA_RECEPTION.isApplicable(block)) {
                ++receivers;
            }
            if (PartAbility.COMPUTATION_DATA_TRANSMISSION.isApplicable(block)) {
                ++transmitters;
            }
        }
        return EUT_PER_HATCH * (receivers + transmitters);
    }

    @Override
    public void formStructure(String structureName) {
        super.formStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        energyUsage = calculateEnergyUsage();
        updateTickSubscription();
        markComputationTopologyDirty();
    }

    @Override
    public void invalidateStructure(String structureName) {
        super.invalidateStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        energyUsage = 0;
        updateComputationBridgeActive(false);
        updateTickSubscription();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        scheduleForNextServerTick(this::updateTickSubscription);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        clearRuntimeState();
    }

    @Override
    public void onPartUnload() {
        super.onPartUnload();
        clearRuntimeState();
    }

    private void clearRuntimeState() {
        energyUsage = 0;
        updateComputationBridgeActive(false);
        if (tickSubs != null) {
            tickSubs.unsubscribe();
            tickSubs = null;
        }
    }

    protected void updateTickSubscription() {
        if (isFormed() && isWorkingEnabled()) {
            tickSubs = subscribeServerTick(tickSubs, this::tick);
        } else if (tickSubs != null) {
            tickSubs.unsubscribe();
            tickSubs = null;
        }
    }

    public void tick() {
        if (energyContainer == null) {
            updateComputationBridgeActive(false);
            getWorkLogic().setWaiting(Component.translatable("gtpm.recipe_logic.insufficient_in").append(": ")
                    .append(EURecipeCapability.CAP.getName()));
            updateTickSubscription();
            return;
        }

        int energyToConsume = getEnergyUsage();
        if (energyContainer.getEnergyStored() >= energyToConsume &&
                energyContainer.removeEnergy(energyToConsume) >= energyToConsume) {
            getWorkLogic().setStatus(WorkLogic.Status.WORKING);
            updateComputationBridgeActive(true);
        } else {
            getWorkLogic().setWaiting(Component.translatable("gtpm.recipe_logic.insufficient_in").append(": ")
                    .append(EURecipeCapability.CAP.getName()));
            updateComputationBridgeActive(false);
        }
        updateTickSubscription();
    }

    private void updateComputationBridgeActive(boolean active) {
        if (computationBridgeActive == active) return;
        computationBridgeActive = active;
        markComputationTopologyDirty();
    }

    private void markComputationTopologyDirty() {
        if (getLevel() instanceof ServerLevel serverLevel) {
            ComputationNetworkManager.get(serverLevel).markTopologyDirty();
        }
    }

    public boolean isBridgeActive() {
        return computationBridgeActive && isFormed() && isWorkingEnabled();
    }

    private long getMaxCWUt() {
        if (!isFormed() || !isWorkingEnabled() || !computationBridgeActive) {
            return 0;
        }
        if (!(getLevel() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        for (IMultiPart part : getParts()) {
            if (part instanceof OpticalComputationHatchMachine opticalHatch) {
                return ComputationNetworkManager.get(serverLevel)
                        .getMaxCWUt(opticalHatch.getComputationPort());
            }
        }
        return 0;
    }

    private long getUsedCWUt() {
        if (!isFormed() || !isWorkingEnabled() || !computationBridgeActive) {
            return 0;
        }
        if (!(getLevel() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        for (IMultiPart part : getParts()) {
            if (part instanceof OpticalComputationHatchMachine opticalHatch) {
                return ComputationNetworkManager.get(serverLevel)
                        .getUsedCWUt(opticalHatch.getComputationPort());
            }
        }
        return 0;
    }

    public int getEnergyUsage() {
        return isFormed() ? energyUsage : 0;
    }

    @Override
    public boolean isWorkingEnabled() {
        return !getWorkLogic().isSuspend();
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {
        if (isWorkingAllowed) {
            getWorkLogic().setStatus(WorkLogic.Status.IDLE);
        } else {
            getWorkLogic().setStatus(WorkLogic.Status.SUSPEND);
            updateComputationBridgeActive(false);
        }
        updateTickSubscription();
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        boolean formed = isFormed();
        boolean workingEnabled = isWorkingEnabled();
        boolean computationAvailable = formed && workingEnabled && computationBridgeActive;
        MultiblockDisplayText.builder(textList, formed)
                .setWorkingStatus(true, isActive() && workingEnabled)
                .setWorkingStatusKeys(
                        "gtpm.multiblock.idling",
                        "gtpm.multiblock.idling",
                        MultiblockDisplayText.PROVIDING_DATA_KEY)
                .addEnergyUsageExactLine(getEnergyUsage())
                .addComputationUsageLine(computationAvailable ? getMaxCWUt() : 0)
                .addComputationUsageExactLine(computationAvailable ? getUsedCWUt() : 0)
                .addWorkingStatusLine()
                .addLowPowerLine(workingEnabled && getWorkLogic().isWaiting());
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        for (IMultiPart part : getParts()) {
            if (part instanceof IMaintenanceMachine maintenanceMachine) {
                maintenanceMachine.attachMaintenanceTooltips(tooltipsPanel);
            }
        }
    }
}
