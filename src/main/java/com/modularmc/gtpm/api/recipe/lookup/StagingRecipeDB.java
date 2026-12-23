package com.modularmc.gtpm.api.recipe.lookup;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.MapIngredientTypeManager;

import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.*;

@ApiStatus.Internal
public final class StagingRecipeDB {

    private final @NotNull ObjectOpenHashSet<GTRecipeDefinition> recipes = new ObjectOpenHashSet<>();

    /**
     * Add a definition recipe to the DB
     *
     * @param recipe the recipe
     * @return if successful
     */
    public boolean add(@NotNull GTRecipeDefinition recipe) {
        return recipes.add(recipe);
    }

    /**
     * Add a generated runtime recipe when no definition object exists at the source boundary.
     *
     * @param recipe the recipe
     * @return if successful
     */
    public boolean addRuntime(@NotNull GTRecipe recipe) {
        return add(GTRecipeDefinition.fromRuntime(recipe));
    }

    /**
     * Clear the DB
     */
    public void clear() {
        recipes.clear();
        recipes.trim();
    }

    /**
     * Populate a DB with the contents of the staging DB
     *
     * @param db the db to populate
     */
    public void populateDB(@NotNull RecipeDB db) {
        var frequencies = inputFrequencies();
        for (GTRecipeDefinition definition : recipes) {
            GTRecipe runtime = definition.toRuntime();
            ObjectList<Pair<RecipeCapability<?>, Object>> flattedContent = flattenedContent(definition);
            flattedContent.sort(Comparator.comparingInt(entry -> frequencies.getInt(entry.right())));
            ObjectList<List<AbstractMapIngredient>> inputs = new ObjectArrayList<>(flattedContent.size());
            for (var entry : flattedContent) {
                var ingredients = MapIngredientTypeManager.getFrom(entry.right(), entry.left());
                MapIngredientPool.applyPooling(ingredients);
                inputs.add(ingredients);
            }
            boolean result = db.add(runtime, inputs);
            if (result) {
                definition.recipeCategory.addRecipe(definition);
            } else {
                GTPM.LOGGER.warn("failed to add recipe from staging into lookup DB: {}", definition.getId());
            }
        }
    }

    /**
     * @return a map of the amount of times every input is used
     */
    private @NotNull Object2IntMap<Object> inputFrequencies() {
        var map = new Object2IntOpenHashMap<>();
        for (GTRecipeDefinition recipe : recipes) {
            recipe.inputs.forEach((cap, list) -> {
                for (var input : compressedContent(list, cap)) {
                    map.addTo(input, 1);
                }
            });
            recipe.tickInputs.forEach((cap, list) -> {
                for (var input : compressedContent(list, cap)) {
                    map.addTo(input, 1);
                }
            });
        }
        return map;
    }

    /**
     * @param list the list of content
     * @param cap  the RecipeCapability for the content
     * @return the compressed ingredient form of the content
     */
    private static @NotNull List<Object> compressedContent(@NotNull List<Content> list,
                                                           @NotNull RecipeCapability<?> cap) {
        var contentList = list.stream()
                .map(Content::getContent)
                .toList();
        return cap.compressIngredients(contentList);
    }

    /** The frequency sort consumes individual entries, so no intermediate map or per-capability merge is needed. */
    private static ObjectList<Pair<RecipeCapability<?>, Object>> flattenedContent(GTRecipeDefinition recipe) {
        var inputs = new ObjectArrayList<Pair<RecipeCapability<?>, Object>>();
        appendInputs(inputs, recipe.inputs);
        appendInputs(inputs, recipe.tickInputs);
        return inputs;
    }

    private static void appendInputs(ObjectList<Pair<RecipeCapability<?>, Object>> inputs,
                                     Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        for (var it = Reference2ObjectMaps.fastIterator(contents); it.hasNext();) {
            var entry = it.next();
            var cap = entry.getKey();
            if (cap.isRecipeSearchFilter()) {
                for (var content : entry.getValue()) inputs.add(Pair.of(cap, content.content));
            }
        }
    }
}
