package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.multiblock.ProcessingMultiblockMachine;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class LargeChemicalReactorMachine extends ProcessingMultiblockMachine {

    public static final MachineFactory FACTORY = new MachineFactory(LargeChemicalReactorMachine::new,
            OverclockingLogic.PERFECT_SUBTICK);

    public LargeChemicalReactorMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public OverclockingLogic getOverclock() {
        return FACTORY.overclock();
    }
}
