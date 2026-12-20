package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MultiSmelterMachine extends CoilWorkableElectricMultiblockMachine {

    public MultiSmelterMachine(BlockEntityCreationInfo info) {
        super(info);
        attachPersistentTrait("parallel", new ParallelSetting());
    }

    @Override
    public OverclockingLogic getOverclock() {
        return OverclockingLogic.LOSSY;
    }

    @Override
    public long getMaxParallels() {
        return 32L * getCoilType().getLevel();
    }

    @Override
    public ModifierFunction parallelModifier(GTRecipe recipe, long parallels) {
        // The coil determines throughput even when the player requests fewer copies.
        long duration = 256 * parallels / getMaxParallels();
        long eut = 4 * (long) (parallels / (8.0 * getCoilType().getEnergyDiscount()));
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .durationModifier(new ContentModifier(0, duration))
                .eutModifier(new ContentModifier(0, Math.max(1, eut)))
                .parallels(parallels)
                .build();
    }
}
