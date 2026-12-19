package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Restricts individual products to physical layers before color and endpoint selection.
 * A machine owns its layer table for the lifetime of the formed structure. Resolve and consume it on the level
 * thread only. A saved receipt retains the original product index when other outputs have already been delivered.
 */
@NullMarked
public interface LayeredRecipeOutput {

    /**
     * Returns a borrowed table in original recipe order, null for ordinary routing, or an empty table when
     * the structure is unavailable. NO_DATA and trailing missing layers are intentionally omitted on initial
     * placement. A previously accepted layer that disappears during a retry must retain its balance.
     * This query must not mutate storage, roll probabilities or throw for an unformed machine.
     */
    @Nullable
    List<RecipeHandlerList> outputLayers(GTRecipe recipe, RecipeCapability<?> capability);

    /**
     * Binds a job before the first roll. The returned execution copy doubles as the display and saved recipe.
     * Shared recipe definitions stay untouched. Calling this again on a bound job preserves its original indices.
     */
    default GTRecipe bindLayers(GTRecipe recipe) {
        return recipe.withOutputs(bindLayers(recipe, recipe.outputs), bindLayers(recipe, recipe.tickOutputs));
    }

    private Reference2ObjectMap<RecipeCapability<?>, List<Content>> bindLayers(GTRecipe recipe,
                                                                               Reference2ObjectMap<RecipeCapability<?>, List<Content>> outputs) {
        var result = outputs;
        for (var it = Reference2ObjectMaps.fastIterator(outputs); it.hasNext();) {
            var entry = it.next();
            var layers = outputLayers(recipe, entry.getKey());
            if (layers == null) continue;
            var bound = bind(entry.getValue(), layers);
            if (bound == entry.getValue()) continue;
            if (result == outputs) result = new Reference2ObjectArrayMap<>(outputs);
            result.put(entry.getKey(), bound);
        }
        return result;
    }

    /** Retains product positions through omitted layers and chance rolls. Empty tables may recover on re-formation. */
    static List<Content> bind(List<Content> products, List<RecipeHandlerList> layers) {
        if (products.isEmpty() || products.getFirst().outputLayer >= 0) return products;
        var bound = new ObjectArrayList<Content>(products.size());
        for (int index = 0; index < products.size(); index++) {
            if (!layers.isEmpty() && (index >= layers.size() || layers.get(index) == RecipeHandlerList.NO_DATA))
                continue;
            bound.add(products.get(index).atLayer(index));
        }
        return bound;
    }
}
