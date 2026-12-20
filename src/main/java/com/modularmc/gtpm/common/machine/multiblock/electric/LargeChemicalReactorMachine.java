package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.multiblock.ProcessingMultiblockMachine;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class LargeChemicalReactorMachine extends ProcessingMultiblockMachine {

    public LargeChemicalReactorMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public OverclockingLogic getOverclock() {
        return OverclockingLogic.PERFECT_SUBTICK;
    }
}
