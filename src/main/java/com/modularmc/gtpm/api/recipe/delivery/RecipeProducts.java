package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.mmclutils.api.inventory.FluidStackStrategy;
import com.modularmc.mmclutils.api.inventory.ItemStackStrategy;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenCustomHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Material display for one job or the sum of several. Keys preserve components and the first occurrence order.
 * Building a view never rolls a chance or consults output storage. Callers must not modify the icon stacks.
 */
@NullMarked
public final class RecipeProducts {

    private final Object2ObjectLinkedOpenCustomHashMap<ItemStack, OutputEstimate> items = new Object2ObjectLinkedOpenCustomHashMap<>(
            2, ItemStackStrategy.comparingAllButCount());
    private final Object2ObjectLinkedOpenCustomHashMap<FluidStack, OutputEstimate> fluids = new Object2ObjectLinkedOpenCustomHashMap<>(
            2, FluidStackStrategy.comparingAllButAmount());

    private final @Nullable GTRecipe source;

    private RecipeProducts(@Nullable GTRecipe recipe) {
        this.source = recipe;
        if (recipe == null) return;
        int tier = RecipeHelper.getPreOCRecipeEuTier(recipe);
        add(recipe, tier, recipe.getOutputContents(ItemRecipeCapability.CAP), 1, items,
                OutputEstimate::item, ItemStack::isEmpty);
        add(recipe, tier, recipe.getTickOutputContents(ItemRecipeCapability.CAP), recipe.duration, items,
                OutputEstimate::item, ItemStack::isEmpty);
        add(recipe, tier, recipe.getOutputContents(FluidRecipeCapability.CAP), 1, fluids,
                OutputEstimate::fluid, FluidStack::isEmpty);
        add(recipe, tier, recipe.getTickOutputContents(FluidRecipeCapability.CAP), recipe.duration, fluids,
                OutputEstimate::fluid, FluidStack::isEmpty);
    }

    /** Modified recipes are immutable during execution. Equality by recipe ID would reuse another job's count. */
    public static RecipeProducts of(GTRecipe recipe, @Nullable RecipeProducts previous) {
        return previous != null && previous.source == recipe ? previous : new RecipeProducts(recipe);
    }

    private static <T> void add(GTRecipe recipe, int tier, List<Content> entries, int ticks,
                                Object2ObjectLinkedOpenCustomHashMap<T, OutputEstimate> totals,
                                Function<Content, T> icon, Predicate<T> empty) {
        for (var output : entries) {
            var key = icon.apply(output);
            if (empty.test(key)) continue;
            totals.merge(key, OutputEstimate.of(output, recipe, tier).overTicks(ticks), OutputEstimate::plus);
        }
    }

    /** Each occupied slot contributes once, even when several slots have a shared progress bar. */
    public static RecipeProducts sum(List<RecipeProducts> jobs) {
        if (jobs.size() == 1) return jobs.getFirst();
        var total = new RecipeProducts(null);
        for (var job : jobs) {
            job.items.forEach((item, amount) -> total.items.merge(item, amount, OutputEstimate::plus));
            job.fluids.forEach((fluid, amount) -> total.fluids.merge(fluid, amount, OutputEstimate::plus));
        }
        return total;
    }

    /** Quantities, chance, order and number of entries for the same resource do not affect progress grouping. */
    public boolean sameResources(RecipeProducts other) {
        return items.keySet().equals(other.items.keySet()) && fluids.keySet().equals(other.fluids.keySet());
    }

    public boolean isEmpty() {
        return items.isEmpty() && fluids.isEmpty();
    }

    public void forEachItem(BiConsumer<ItemStack, OutputEstimate> consumer) {
        items.forEach(consumer);
    }

    public void forEachFluid(BiConsumer<FluidStack, OutputEstimate> consumer) {
        fluids.forEach(consumer);
    }
}
