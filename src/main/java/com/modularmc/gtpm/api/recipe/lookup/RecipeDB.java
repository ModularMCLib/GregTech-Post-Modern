package com.modularmc.gtpm.api.recipe.lookup;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.PatternInput;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.MapIngredientTypeManager;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.item.armor.PowerlessJetpack;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import com.mojang.datafixers.util.Either;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

/**
 * Data structure storing recipes by their input ingredients
 */
@NullMarked
public final class RecipeDB {

    private Branch rootBranch = new Branch();

    /**
     * Clear the DB
     */
    @ApiStatus.Internal
    public void clear() {
        rootBranch = new Branch();
    }

    /**
     * Find a GT Recipe
     *
     * @param holder the holder to search
     * @return the recipe
     */
    public @Nullable GTRecipe find(IRecipeCapabilityHolder holder) {
        return find(holder, r -> RecipeHelper.matchRecipe(holder, r.derive()).isSuccess());
    }

    /**
     * Find a GT Recipe
     *
     * @param holder    the holder to search
     * @param predicate the predicate to determine recipe validity
     * @return the recipe
     */
    public @Nullable GTRecipe find(IRecipeCapabilityHolder holder, Predicate<GTRecipe> predicate) {
        List<List<AbstractMapIngredient>> list = fromHolder(holder);
        if (list == null) {
            return null;
        }
        return find(list, predicate);
    }

    /**
     * Find a GT Recipe
     *
     * @param list      the ingredients to search
     * @param predicate the predicate to determine recipe validity
     * @return the recipe
     */
    @ApiStatus.Internal
    @VisibleForTesting
    public @Nullable GTRecipe find(List<List<AbstractMapIngredient>> list,
                                   Predicate<GTRecipe> predicate) {
        var iter = new RecipeIterator(this, list, predicate);
        return iter.hasNext() ? iter.next() : null;
    }

    /** Lookup for a single search ingredient, such as a smart cover checking an item without a machine. */
    public @Nullable GTRecipe find(RecipeCapability<?> capability, Object ingredient) {
        return find(List.of(MapIngredientTypeManager.getFrom(ingredient, capability)), recipe -> true);
    }

    /**
     * Create an iterator for a search space
     *
     * @param holder    the holder to search
     * @param predicate the predicate to determine recipe validity
     * @return an iterator
     */
    public @Nullable RecipeIterator iterator(IRecipeCapabilityHolder holder,
                                             Predicate<GTRecipe> predicate) {
        List<List<AbstractMapIngredient>> list = fromHolder(holder);
        if (list == null) {
            return null;
        }
        return new RecipeIterator(this, list, predicate);
    }

    /**
     * Converts a Recipe Capability holder's handlers into a list of {@link AbstractMapIngredient}
     *
     * @param holder the capability holder to query handlers from
     * @return a list of all the AbstractMapIngredients in the handlers
     */
    private @Nullable List<List<AbstractMapIngredient>> fromHolder(IRecipeCapabilityHolder holder) {
        var handlerLists = holder.getCapabilitiesForIO(IO.IN);
        if (handlerLists.isEmpty()) {
            return null;
        }

        // the initial capacity is a "feel-good" value because it's faster to just grow the list
        // than to calculate an accurate value.
        List<List<AbstractMapIngredient>> list = new ObjectArrayList<>(handlerLists.size() * 8);
        ReferenceOpenHashSet<IRecipeHandler<?>> visited = null;
        for (var handlerList : handlerLists) {
            if (handlerList instanceof PatternInput slot) {
                if (!slot.available()) continue;
                if (visited == null) visited = new ReferenceOpenHashSet<>();
            }
            for (var capability : handlerList.getCapabilities()) {
                if (!capability.isRecipeSearchFilter()) continue;
                for (var handler : handlerList.getCapability(capability)) {
                    if (!handler.shouldSearchContent() || visited != null && !visited.add(handler)) continue;
                    var compressed = capability.compressIngredients(handler.getContents());
                    for (var ingredient : compressed) {
                        list.add(MapIngredientTypeManager.getFrom(ingredient, capability));
                    }
                }
            }
        }
        if (list.isEmpty()) {
            return null;
        }
        return list;
    }

    /** Only staging creates maps. Failed lookups must not mutate the published recipe tree. */
    private static final class Branch {

        private @Nullable Object2ObjectOpenHashMap<AbstractMapIngredient, Either<GTRecipe, Branch>> nodes;
        private @Nullable Object2ObjectOpenHashMap<AbstractMapIngredient, Either<GTRecipe, Branch>> specialNodes;

        private Object2ObjectOpenHashMap<AbstractMapIngredient, Either<GTRecipe, Branch>> writable(AbstractMapIngredient key) {
            if (key.isSpecialIngredient()) {
                if (specialNodes == null) specialNodes = new Object2ObjectOpenHashMap<>(2);
                return specialNodes;
            }
            if (nodes == null) nodes = new Object2ObjectOpenHashMap<>(2);
            return nodes;
        }

        private @Nullable Either<GTRecipe, Branch> find(AbstractMapIngredient key) {
            var map = key.isSpecialIngredient() ? specialNodes : nodes;
            return map == null ? null : map.get(key);
        }

        private boolean isEmpty() {
            return (nodes == null || nodes.isEmpty()) && (specialNodes == null || specialNodes.isEmpty());
        }
    }

    /**
     * Add a recipe.
     *
     * @param recipe      the recipe to add
     * @param ingredients the ingredients in optimal order, comprising the recipe
     * @return if successful
     */
    boolean add(GTRecipe recipe, List<@Unmodifiable List<AbstractMapIngredient>> ingredients) {
        // Add combustion fuels to the Powerless Jetpack
        if (recipe.recipeType == GTRecipeTypes.COMBUSTION_GENERATOR_FUELS) {
            Content content = recipe.getInputContents(FluidRecipeCapability.CAP).getFirst();
            SizedFluidIngredient fluid = FluidRecipeCapability.CAP.of(content.content);
            PowerlessJetpack.FUELS.putIfAbsent(fluid, recipe.duration);
        }
        return addRecursive(recipe, ingredients, rootBranch, 0);
    }

    /**
     * Recursively adds a recipe.
     *
     * @param recipe      the recipe to add
     * @param ingredients the ingredients to find the recipe with
     * @param branch      the branch to add ingredients to
     * @param index       the index of the ingredient list to check
     * @return if successful
     */
    private boolean addRecursive(GTRecipe recipe,
                                 List<@Unmodifiable List<AbstractMapIngredient>> ingredients,
                                 Branch branch, int index) {
        if (index >= ingredients.size()) {
            return true;
        }
        boolean lastIngredient = index == ingredients.size() - 1;
        var current = ingredients.get(index);
        for (AbstractMapIngredient ingredient : current) {
            var nodes = branch.writable(ingredient);
            var either = nodes.compute(ingredient, (k, v) -> {
                if (lastIngredient) {
                    // last ingredient
                    if (v == null) {
                        // no existing leaf, add the recipe
                        return Either.left(recipe);
                    }
                    if (v.left().isEmpty() || !v.left().get().equals(recipe)) {
                        // empty recipe or different recipe exists already, conflict
                        if (GTPMConfigHolder.INSTANCE.dev.debug || GTPM.isDev()) {
                            GTPM.LOGGER.warn(
                                    "Recipe duplicate or conflict found in GTRecipeType {} and was not added. See next lines for details",
                                    BuiltInRegistries.RECIPE_TYPE.getKey(recipe.recipeType));
                            if (v.left().isPresent()) {
                                GTPM.LOGGER.warn("Attempted to add GTRecipe: {}, which conflicts with {}",
                                        recipe.getId(), v.left().get().getId());
                            } else {
                                GTPM.LOGGER.warn("Attempted to add GTRecipe: {}, without exact duplicate/conflict",
                                        recipe.getId());
                            }
                        }
                    }
                    // maintain existing recipe, even on conflicts
                    // if there was no conflict but a recipe was still present, it was added on an earlier recurse,
                    // and this will carry the result further back in the call stack
                    return v;
                }
                // if there is an existing ingredient, use it, otherwise create a new branch for the ingredient
                return v == null ? Either.right(new Branch()) : v;
            });
            if (either.left().isPresent()) {
                if (either.left().get() == recipe) {
                    // recipe was successfully added, continue to add the other paths
                    continue;
                }
                // there was already a recipe here, fail on the conflict
                return false;
            }
            boolean added = either.right()
                    .filter(b -> addRecursive(recipe, ingredients, b, index + 1))
                    .isPresent();
            if (!added) {
                if (lastIngredient) {
                    // remove the recipe
                    nodes.remove(ingredient);
                } else {
                    var child = nodes.get(ingredient);
                    if (child != null && child.right().isPresent()) {
                        var childBranch = child.right().get();
                        if (childBranch.isEmpty()) {
                            // remove the branch if it was the only thing in it
                            nodes.remove(ingredient);
                        }
                    }
                }
                return false;
            }
        }
        return true;
    }

    /** One cursor per visited branch, regardless of the number of input slots or tag alternatives. */
    private static final class Cursor {

        private final Branch branch;
        private final @Nullable Cursor parent;
        private int slot;
        private int alternative;

        private Cursor(Branch branch, @Nullable Cursor parent) {
            this.branch = branch;
            this.parent = parent;
        }

        private @Nullable AbstractMapIngredient next(List<List<AbstractMapIngredient>> inputs) {
            while (slot < inputs.size()) {
                var choices = inputs.get(slot);
                if (alternative < choices.size()) return choices.get(alternative++);
                slot++;
                alternative = 0;
            }
            return null;
        }
    }

    public static final class RecipeIterator implements Iterator<GTRecipe> {

        private final List<List<AbstractMapIngredient>> ingredients;
        private final Predicate<GTRecipe> predicate;
        private @Nullable Cursor cursor;
        private @Nullable GTRecipe next;

        @VisibleForTesting
        public RecipeIterator(RecipeDB db, List<List<AbstractMapIngredient>> ingredients,
                              Predicate<GTRecipe> predicate) {
            this.ingredients = ingredients;
            this.predicate = predicate;
            cursor = new Cursor(db.rootBranch, null);
        }

        /** Start an independent traversal for another machine mode during this same search. */
        @ApiStatus.Internal
        public RecipeIterator forDatabase(RecipeDB db) {
            return new RecipeIterator(db, ingredients, predicate);
        }

        @Override
        public boolean hasNext() {
            if (next != null) return true;
            while (cursor != null) {
                var ingredient = cursor.next(ingredients);
                if (ingredient == null) {
                    cursor = cursor.parent;
                    continue;
                }
                var node = cursor.branch.find(ingredient);
                if (node == null) continue;
                var recipe = node.left().orElse(null);
                if (recipe == null) {
                    cursor = new Cursor(node.right().orElseThrow(), cursor);
                } else if (predicate.test(recipe)) {
                    next = recipe;
                    return true;
                }
            }
            return false;
        }

        @Override
        public GTRecipe next() {
            if (!hasNext()) throw new NoSuchElementException();
            var result = next;
            next = null;
            return result;
        }
    }
}
