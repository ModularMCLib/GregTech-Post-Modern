package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.IOpticalDataAccessHatch;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.part.MultiblockPartMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.DataBankMachine;
import com.modularmc.gtpm.common.pipelike.optical.LevelOpticalPipeNet;
import com.modularmc.gtpm.common.pipelike.optical.ResearchNetwork;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

public class OpticalDataHatchMachine extends MultiblockPartMachine
                                     implements IOpticalDataAccessHatch {

    @Getter
    private final boolean isTransmitter;

    public OpticalDataHatchMachine(BlockEntityCreationInfo info, boolean isTransmitter) {
        super(info);
        this.isTransmitter = isTransmitter;
    }

    @Override
    public boolean isRecipeAvailable(@NotNull GTRecipeType recipeType, @NotNull ResourceLocation recipeId) {
        if (!isFormed()) return false;
        if (!isTransmitter) return ResearchNetwork.available(this, recipeType, recipeId);
        var bank = transmittingBank();
        return bank != null && bank.isRecipeAvailable(recipeType, recipeId);
    }

    public @Nullable DataBankMachine transmittingBank() {
        if (!isTransmitter || !isFormed()) return null;
        for (var controller : getControllers()) {
            if (controller instanceof DataBankMachine bank) return bank;
        }
        return null;
    }

    @Override
    public void notifyListeners() {
        if (getLevel() instanceof ServerLevel level) LevelOpticalPipeNet.getOrCreate(level).invalidateResearch();
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        super.addedToController(controller, structureName);
        notifyListeners();
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        notifyListeners();
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String structureName) {
        return false;
    }
}
