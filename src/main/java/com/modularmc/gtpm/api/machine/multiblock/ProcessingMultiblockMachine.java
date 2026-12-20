package com.modularmc.gtpm.api.machine.multiblock;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;

import org.jspecify.annotations.NullMarked;

/** Processing lines that can spend spare voltage on more copies at one tick. */
@NullMarked
public class ProcessingMultiblockMachine extends WorkableElectricMultiblockMachine {

    public ProcessingMultiblockMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public OverclockingLogic getOverclock() {
        return OverclockingLogic.LOSSY_SUBTICK;
    }
}
