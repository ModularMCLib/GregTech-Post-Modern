package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.api.multiblock.TierEffect;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MultiSmelterMachine extends CoilWorkableElectricMultiblockMachine {

    private static final TierEffect<MultiSmelterMachine> PARALLELS = ICoilType.SMELTING
            .from(MultiSmelterMachine::getCoilType);
    public static final MachineFactory FACTORY = new MachineFactory(MultiSmelterMachine::new, OverclockingLogic.LOSSY,
            PARALLELS.tips());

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
        return PARALLELS.value(this);
    }

    @Override
    public ModifierFunction parallelModifier(GTRecipe recipe, long parallels) {
        // The coil determines throughput even when the player requests fewer copies.
        long duration = 256 * parallels / getMaxParallels();
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .durationModifier(new ContentModifier(0, duration))
                .eutModifier(new ContentModifier(0, getCoilType().smeltingPower(parallels)))
                .parallels(parallels)
                .build();
    }
}
