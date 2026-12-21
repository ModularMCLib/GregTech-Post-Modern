package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.tooltip.TipSpec;

import org.jspecify.annotations.NullMarked;

import java.util.function.Function;
import java.util.function.ToLongFunction;

/** A reusable tier or structure calculation and the description shown before the structure is formed. */
@NullMarked
public record TierEffect<T>(ToLongFunction<T> formula, TipSpec tips) {

    public long value(T source) {
        return formula.applyAsLong(source);
    }

    /** Bind the source once at registration. Both the display and the calculation keep the same rule. */
    public <M> TierEffect<M> from(Function<M, T> source) {
        return new TierEffect<>(machine -> value(source.apply(machine)), tips);
    }
}
