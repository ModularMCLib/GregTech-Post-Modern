package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import org.jspecify.annotations.NullMarked;

/** The display uses exact integers for guaranteed amounts and floating point only for expected rates. */
@NullMarked
public record OutputEstimate(long minimum, long maximum, double expected, boolean approximate) {

    /** Adds display estimates without narrowing guaranteed counts to floating point or stack sizes. */
    public OutputEstimate plus(OutputEstimate other) {
        return new OutputEstimate(MathUtils.saturatedAddNonNegative(minimum, other.minimum),
                MathUtils.saturatedAddNonNegative(maximum, other.maximum), expected + other.expected,
                approximate || other.approximate);
    }

    OutputEstimate overTicks(int ticks) {
        if (ticks == 1) return this;
        return new OutputEstimate(MathUtils.saturatedMultiplyNonNegative(minimum, ticks),
                MathUtils.saturatedMultiplyNonNegative(maximum, ticks), expected * ticks, approximate);
    }

    public static ItemStack item(Content output) {
        var ingredient = ((SizedIngredient) output.content).ingredient();
        if (ingredient.getCustomIngredient() instanceof IntProviderIngredient ranged) ingredient = ranged.getInner();
        var items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copyWithCount(1);
    }

    public static FluidStack fluid(Content output) {
        var ingredient = ((SizedFluidIngredient) output.content).ingredient();
        if (ingredient instanceof IntProviderFluidIngredient ranged) ingredient = ranged.getInner();
        var fluids = ingredient.getStacks();
        return fluids.length == 0 ? FluidStack.EMPTY : fluids[0].copyWithAmount(1);
    }

    public static OutputEstimate of(Content output, GTRecipe recipe, int tier) {
        var range = output.range();
        long min = range == null ? output.amount() :
                MathUtils.saturatedMultiplyNonNegative(range.getMinValue(), output.units);
        long max = range == null ? min : MathUtils.saturatedMultiplyNonNegative(range.getMaxValue(), output.units);
        double average = min + (max - min) / 2d;
        if (output.chance < output.maxChance) {
            var boost = recipe.getType().getChanceFunction();
            double scale = (double) recipe.getTotalRuns() *
                    boost.getBoostedChance(output, tier, tier + recipe.ocLevel) /
                    output.maxChance;
            return new OutputEstimate(Math.max(1, Math.round(min * scale)), Math.max(1, Math.round(max * scale)),
                    average * scale, true);
        }
        return new OutputEstimate(min, max, average, range != null);
    }
}
