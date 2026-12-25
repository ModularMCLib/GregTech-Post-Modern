package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.StructureTier.ItemTips;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternFacts;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.mmclutils.utils.MathUtils;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;
import java.util.function.ToLongFunction;

/** A reusable tier or structure calculation and the description shown before the structure is formed. */
@NullMarked
public record TierEffect<T>(Function<MultiblockControllerMachine, @Nullable T> source, ToLongFunction<T> formula,
                            TipSpec tips, @Nullable ItemTips<T> itemTips) {

    public long value(MultiblockControllerMachine machine) {
        T tier = source.apply(machine);
        return tier == null ? 0 : valueOf(tier);
    }

    public long valueOf(T tier) {
        return formula.applyAsLong(tier);
    }

    /** Add a non-negative contribution to the current hatch or machine limit without wrapping a long. */
    public long addTo(long base, MultiblockControllerMachine machine) {
        return MathUtils.saturatedAddNonNegative(base, value(machine));
    }

    /** A missing section contributes nothing. Read its current facts only while it is formed. */
    public static TierEffect<MultiblockControllerMachine> whenFormed(String structure,
                                                                     ToLongFunction<PatternFacts> bonus, TipSpec tips) {
        return new TierEffect<>(machine -> machine.isStructureFormed(structure) ? machine : null,
                machine -> bonus.applyAsLong(machine.getMultiblockState(structure).getFacts()), tips, null);
    }
}
