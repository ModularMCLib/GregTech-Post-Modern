package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.multiblock.ProcessingMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import org.jspecify.annotations.NullMarked;

import static com.modularmc.gtpm.common.data.GTStructureTiers.COIL;

@NullMarked
public final class MultiSmelterMachine extends ProcessingMultiblockMachine {

    public static final MachineFactory FACTORY = new MachineFactory(MultiSmelterMachine::new, OverclockingLogic.LOSSY,
            COIL.smelting.tips());

    public MultiSmelterMachine(BlockEntityCreationInfo info) {
        super(info);
        attachPersistentTrait("parallel", new ParallelSetting());
    }

    @Override
    public OverclockingLogic getOverclock() {
        return FACTORY.overclock();
    }

    @Override
    public long getMaxParallels() {
        return COIL.smelting.value(this);
    }

    @Override
    public ModifierFunction parallelModifier(GTRecipe recipe, long parallels) {
        // The coil determines throughput even when the player requests fewer copies.
        var coil = getTier(COIL);
        long duration = 256 * parallels / COIL.smelting.valueOf(coil);
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .durationModifier(new ContentModifier(0, duration))
                .eutModifier(new ContentModifier(0, COIL.smeltingPower(coil, parallels)))
                .parallels(parallels)
                .build();
    }
}
