package com.modularmc.gtpm.common.machine.multiblock.electric.research;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.fancy.TooltipsPanel;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.NetworkedComputationContainer;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;
import com.modularmc.gtpm.common.machine.multiblock.part.ObjectHolderMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.OpticalComputationHatchMachine;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Set;

@TransKey("gtpm.multiblock.research_station.researching")
@EnUS("§6Researching.")
@ZhCN("§6研究中…")
@TransPrefix(valuePrefix = "gtpm.machine.research_station")
@VariantEnUS(id = "researching", value = "Researching.")
@VariantZhCN(id = "researching", value = "研究中。")
public class ResearchStationMachine extends WorkableElectricMultiblockMachine {

    @Getter
    private final NetworkedComputationContainer importComputation;
    @Getter
    private @Nullable ObjectHolderMachine objectHolder;

    public ResearchStationMachine(BlockEntityCreationInfo info) {
        super(info);
        this.importComputation = attachTrait(new NetworkedComputationContainer(IO.IN));
    }

    @Override
    public void formStructure(String structureName) {
        super.formStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        for (IMultiPart part : getParts()) {
            if (part instanceof ObjectHolderMachine holder) {
                if (holder.getFrontFacing() != getFrontFacing().getOpposite()) {
                    invalidateStructure(structureName);
                    return;
                }
                this.objectHolder = holder;
            }
        }

        if (objectHolder == null) {
            invalidateStructure(structureName);
        }
    }

    @Override
    public boolean checkPattern(String structureName) {
        if (!super.checkPattern(structureName)) return false;
        Set<IMultiPart> candidateParts = getMultiblockState(structureName).getFacts().getOrDefault("parts",
                Collections.emptySet());
        for (IMultiPart part : candidateParts) {
            if (part instanceof ObjectHolderMachine holder && holder.getFrontFacing() != getFrontFacing().getOpposite())
                return false;
        }
        return true;
    }

    @Override
    public void invalidateStructure(String structureName) {
        boolean defaultStructure = DEFAULT_STRUCTURE.equals(structureName);
        if (defaultStructure) {
            for (IMultiPart part : getParts()) {
                if (part instanceof ObjectHolderMachine holder && holder == objectHolder) {
                    holder.setLocked(false);
                }
            }
            objectHolder = null;
        }
        super.invalidateStructure(structureName);
    }

    @Override
    public boolean regressWhenWaiting() {
        return false;
    }

    private long getMaxComputation() {
        if (!(getLevel() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        for (IMultiPart part : getParts()) {
            if (part instanceof OpticalComputationHatchMachine opticalMachine) {
                return ComputationNetworkManager.get(serverLevel)
                        .getMaxCWUt(opticalMachine.getComputationPort());
            }
        }
        return 0;
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        var workLogic = getWorkLogic();
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(workLogic.isWorkingEnabled(), workLogic.isActive())
                .setWorkingStatusKeys("gtpm.multiblock.idling", "gtpm.multiblock.work_paused",
                        "gtpm.multiblock.research_station.researching")
                .addEnergyUsageLine(energyContainer)
                .addEnergyTierLine(getVoltageTier())
                .addWorkingStatusLine()
                .addComputationUsageLine(getMaxComputation())
                .addProgressLineOnlyPercent(recipeLogic.getProgressPercent());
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
