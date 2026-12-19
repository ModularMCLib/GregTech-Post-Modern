package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveRolls;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.mmclutils.api.inventory.FluidStackStrategy;
import com.modularmc.mmclutils.api.inventory.ItemStackStrategy;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Material display for one job or the sum of several. Keys preserve components and the first occurrence order.
 * Estimating quantities never rolls a chance or consults output storage. Callers must not modify the icon stacks.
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
        if (recipe != null) {
            add(recipe, false);
            add(recipe, true);
        }
    }

    /** Modified recipes are immutable during execution. Equality by recipe ID would reuse another job's count. */
    public static RecipeProducts of(GTRecipe recipe, @Nullable RecipeProducts previous) {
        return previous != null && previous.source == recipe ? previous : new RecipeProducts(recipe);
    }

    private void add(GTRecipe recipe, boolean tick) {
        var stage = tick ? recipe.tickOutputs : recipe.outputs;
        if (stage.isEmpty()) return;
        int ticks = tick ? recipe.duration : 1;
        int groupSpace = 0;
        for (var it = Reference2ObjectMaps.fastIterator(stage); it.hasNext();) {
            var entry = it.next();
            var cap = entry.getKey();
            if (cap != ItemRecipeCapability.CAP && cap != FluidRecipeCapability.CAP) continue;
            var logic = recipe.getChanceLogicForCapability(cap, IO.OUT, tick);
            double combined = combinedChance(recipe, logic, entry.getValue());
            for (var output : entry.getValue()) {
                long runs = 1;
                double probability = 1;
                if (output.group != null) {
                    if (groupSpace == 0) groupSpace = ExclusiveRolls.groups(stage).denominator();
                    runs = recipe.getTotalRuns();
                    probability = (double) output.group.chance() / groupSpace *
                            recipe.boostedChance(output) / output.maxChance;
                } else if (output.chance < output.maxChance) {
                    if (logic == ChanceLogic.NONE || output.chance == 0 && output.tierChanceBoost <= 0) continue;
                    runs = recipe.getTotalRuns();
                    probability = logic == ChanceLogic.AND ? combined :
                            logic == ChanceLogic.XOR ? ExclusiveRolls.weight(recipe, output) / combined :
                                    (double) recipe.boostedChance(output) / output.maxChance;
                }
                if (probability <= 0) continue;
                var count = OutputEstimate.of(output, runs, ticks, probability);
                if (cap == ItemRecipeCapability.CAP) {
                    var stack = OutputEstimate.item(output);
                    if (!stack.isEmpty()) items.merge(stack, count, OutputEstimate::plus);
                } else {
                    var stack = OutputEstimate.fluid(output);
                    if (!stack.isEmpty()) fluids.merge(stack, count, OutputEstimate::plus);
                }
            }
        }
    }

    /** Explicit groups are rolled separately. Only ungrouped chance entries share AND or XOR logic. */
    private static double combinedChance(GTRecipe recipe, ChanceLogic logic, List<Content> entries) {
        if (logic != ChanceLogic.AND && logic != ChanceLogic.XOR) return 1;
        boolean joint = logic == ChanceLogic.AND;
        double value = joint ? 1 : 0;
        for (var entry : entries) {
            if (entry.group != null || entry.chance >= entry.maxChance ||
                    entry.chance == 0 && entry.tierChanceBoost <= 0)
                continue;
            if (joint) value *= (double) recipe.boostedChance(entry) / entry.maxChance;
            else value += ExclusiveRolls.weight(recipe, entry);
        }
        return joint ? value : Math.max(ChanceLogic.getMaxChancedValue(), value);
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
