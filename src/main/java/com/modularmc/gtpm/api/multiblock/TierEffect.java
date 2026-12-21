package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternFacts;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.mmclutils.utils.MathUtils;

import org.jspecify.annotations.NullMarked;

import java.util.function.Function;
import java.util.function.ToLongFunction;

/** A reusable tier or structure calculation and the description shown before the structure is formed. */
@NullMarked
public record TierEffect<T>(ToLongFunction<T> formula, TipSpec tips) {

    public long value(T source) {
        return formula.applyAsLong(source);
    }

    /** Add a non-negative contribution to the current hatch or machine limit without wrapping a long. */
    public long addTo(long base, T source) {
        return MathUtils.saturatedAddNonNegative(base, value(source));
    }

    /** A missing section contributes nothing. Read its current facts only while it is formed. */
    public static TierEffect<MultiblockControllerMachine> whenFormed(String structure,
                                                                     ToLongFunction<PatternFacts> bonus, TipSpec tips) {
        return new TierEffect<>(machine -> machine.isStructureFormed(structure) ?
                bonus.applyAsLong(machine.getMultiblockState(structure).getFacts()) : 0, tips);
    }

    /** Bind the source once at registration. Both the display and the calculation keep the same rule. */
    public <M> TierEffect<M> from(Function<M, T> source) {
        return new TierEffect<>(machine -> value(source.apply(machine)), tips);
    }
}
