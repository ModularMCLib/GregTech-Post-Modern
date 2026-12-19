package com.modularmc.gtpm.api.recipe.modifier;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.api.recipe.GTRecipe;

import org.jspecify.annotations.NullMarked;

import java.util.function.ToLongFunction;

/** One machine declaration owns the hardware limit and its position in the modifier chain. */
@NullMarked
public record BuiltInParallel<M extends WorkableMultiblockMachine>(
                                                                   Class<M> type, ToLongFunction<M> capacity,
                                                                   Formula<M> formula)
        implements RecipeModifier {

    /** Reads the formed hardware on the level thread, before clamping the player's request. */
    public long capacityOf(WorkableMultiblockMachine machine) {
        long value = capacity.applyAsLong(type.cast(machine));
        if (value < 1) throw new IllegalArgumentException("Invalid parallel capacity " + value);
        return value;
    }

    @Override
    public ModifierFunction getModifier(MetaMachine machine, GTRecipe recipe) {
        if (!type.isInstance(machine)) return RecipeModifier.nullWrongType(type, machine);
        var setting = machine.getTrait(ParallelSetting.TYPE);
        if (setting == null || setting.getCapacity() == 0) return ModifierFunction.NULL;
        long parallels = ParallelLogic.getParallelAmount(machine, recipe, setting.limit());
        if (parallels == 0) return ModifierFunction.NULL;
        return formula.apply(type.cast(machine), recipe, setting.getCapacity(), parallels);
    }

    /**
     * Supplies only the machine-specific processing costs. Evaluated on the level thread during recipe
     * planning, never during delivery. The machine and recipe are borrowed and must not be changed.
     */
    @FunctionalInterface
    public interface Formula<M extends WorkableMultiblockMachine> {

        /**
         * Returns a modifier for 1..capacity feasible copies, or ModifierFunction.NULL to reject a recipe.
         * Hardware capacity remains independent of the configured limit. Arguments and results are non-null.
         */
        ModifierFunction apply(M machine, GTRecipe recipe, long capacity, long parallels);
    }
}
