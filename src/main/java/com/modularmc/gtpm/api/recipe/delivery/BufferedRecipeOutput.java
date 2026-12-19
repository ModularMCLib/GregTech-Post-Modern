package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.mmclutils.utils.MathUtils;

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

    /**
     * Receives the already resolved, non-null resource and a positive quantity exactly once.
     * Returns the portion discarded at saturation. Invalid quantities are rejected before writing.
     */
    long acceptOutput(K key, long amount);

    /**
     * Checks only resource filters during simulation. On execution each key is committed once to this
     * buffer. Saturation, including overflow during merging, settles the entire amount at this endpoint.
     */
    default List<Content> deposit(List<Content> outputs, boolean simulate) {
        ObjectArrayList<Content> rejected = null;
        var merged = !simulate && outputs.size() > 1 ? new Object2LongLinkedOpenHashMap<K>(outputs.size()) : null;
        for (var output : outputs) {
            T resource = getCapability().of(output.content);
            if (!test(resource)) {
                if (rejected == null) rejected = new ObjectArrayList<>();
                rejected.add(output);
            } else if (!simulate) {
                K key = outputKey(resource);
                if (key == null) continue;
                long amount = output.amount();
                if (merged == null) acceptOutput(key, amount);
                else merged.put(key, MathUtils.saturatedAddNonNegative(merged.getLong(key), amount));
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

    /** Adapts a direct call through the sized handler API. No simulated storage access is needed. */
    default List<T> route(List<?> outputs, boolean simulate) {
        var products = new ObjectArrayList<Content>(outputs.size());
        for (var resource : outputs) {
            var product = RecipeDelivery.resolve(new Content(resource, 1, 1, 0), simulate);
            if (product != null) products.add(product);
        }
        var rejected = deposit(products, simulate);
        if (rejected.isEmpty()) return List.of();
        var leftovers = new ObjectArrayList<T>(rejected.size());
        for (var entry : rejected) leftovers.add(getCapability().of(entry.content));
        return leftovers;
    }

    /** Simulation never visits the backing inventory. Real delivery still resolves the actual contents. */
    @Override
    default List<T> handleRecipe(IO io, GTRecipe recipe, List<?> left, boolean simulate) {
        if (io == IO.OUT) return route(left, simulate);
        return IRecipeHandler.super.handleRecipe(io, recipe, left, simulate);
    }
}
