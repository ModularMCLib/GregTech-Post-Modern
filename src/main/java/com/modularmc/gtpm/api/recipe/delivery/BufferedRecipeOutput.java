package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.recipe.GTRecipe;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * An output that can settle every matching resource in its own buffer on the server thread.
 * A finite inventory must never implement this contract. Routing and filtering precede acceptance.
 * A full key is settled by the buffer, so no remainder is offered to a different output.
 */
@NullMarked
public interface BufferedRecipeOutput<T, K> extends IRecipeHandler<T> {

    /** Resolves a matching resource, or null for an empty recipe tag, without consulting the destination. */
    @Nullable
    K outputKey(T resource);

    /** Samples the non-negative quantity once on actual delivery. Zero means no output. */
    int outputAmount(T resource);

    /**
     * Receives the already resolved, non-null resource and a positive quantity exactly once.
     * Returns the portion discarded at saturation. Invalid quantities are rejected before writing.
     */
    long acceptOutput(K key, long amount);

    /**
     * Resolves one delivery on the level thread. Simulation checks only the filter. Empty tags produce no
     * output. A non-empty return contains only keys rejected by the filter, never overflow from accepted keys.
     */
    default List<T> route(List<?> outputs, boolean simulate) {
        if (outputs.size() == 1) {
            T resource = getCapability().of(outputs.getFirst());
            if (!test(resource)) return List.of(resource);
            if (!simulate) {
                K key = outputKey(resource);
                int count = outputAmount(resource);
                if (key != null && count > 0) acceptOutput(key, count);
            }
            return List.of();
        }
        ObjectArrayList<T> rejected = null;
        var merged = simulate ? null : new Object2LongLinkedOpenHashMap<K>(outputs.size());
        for (var output : outputs) {
            T resource = getCapability().of(output);
            if (!test(resource)) {
                if (rejected == null) rejected = new ObjectArrayList<>();
                rejected.add(resource);
            } else if (merged != null) {
                K key = outputKey(resource);
                int count = outputAmount(resource);
                if (key != null && count > 0) merged.addTo(key, count);
            }
        }
        if (merged != null) {
            for (var it = merged.object2LongEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                acceptOutput(entry.getKey(), entry.getLongValue());
            }
        }
        return rejected == null ? List.of() : rejected;
    }

    /** Simulation never visits the backing inventory. Real delivery still resolves the actual contents. */
    @Override
    default List<T> handleRecipe(IO io, GTRecipe recipe, List<?> left, boolean simulate) {
        if (io == IO.OUT) return route(left, simulate);
        return IRecipeHandler.super.handleRecipe(io, recipe, left, simulate);
    }
}
