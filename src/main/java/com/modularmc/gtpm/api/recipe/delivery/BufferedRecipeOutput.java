package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.recipe.GTRecipe;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * An output that can settle every matching resource in its own buffer on the server thread.
 * A finite inventory must never implement this contract. Routing and filtering precede acceptance.
 * A full key is settled by the buffer, so no remainder is offered to a different output.
 */
@NullMarked
public interface BufferedRecipeOutput<T, K> extends IRecipeHandler<T> {

    /** Resolves a non-null, matching resource without reading the destination or rolling a count. */
    K outputKey(T resource);

    /** Samples the non-negative quantity once on actual delivery. Zero means no output. */
    int outputAmount(T resource);

    /**
     * Receives the already resolved, non-null resource and a positive quantity exactly once.
     * Returns the portion discarded at saturation. Invalid quantities are rejected before writing.
     */
    long acceptOutput(K key, long amount);

    /** Resolves one delivery. The product of list length and per-entry count fits in a long. */
    default void acceptAll(List<T> outputs) {
        if (outputs.size() == 1) {
            T resource = outputs.getFirst();
            int count = outputAmount(resource);
            if (count > 0) acceptOutput(outputKey(resource), count);
            return;
        }
        var merged = new Object2LongLinkedOpenHashMap<K>(outputs.size());
        for (T resource : outputs) {
            int count = outputAmount(resource);
            if (count > 0) merged.addTo(outputKey(resource), count);
        }
        for (var it = merged.object2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            acceptOutput(entry.getKey(), entry.getLongValue());
        }
    }

    /** Simulation never visits the backing inventory. Real delivery still resolves the actual contents. */
    @Override
    default List<T> handleRecipe(IO io, GTRecipe recipe, List<?> left, boolean simulate) {
        if (io == IO.OUT && simulate) return List.of();
        return IRecipeHandler.super.handleRecipe(io, recipe, left, simulate);
    }
}
