package com.modularmc.gtpm.api.recipe.delivery;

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
public record OutputEstimate(long fixedMin, long fixedMax, double chanceMin, double chanceMax) {

    /** Rounding happens only after merging matching entries and jobs. */
    public long minimum() {
        return MathUtils.saturatedAddNonNegative(fixedMin, Math.round(chanceMin));
    }

    public long maximum() {
        return MathUtils.saturatedAddNonNegative(fixedMax, Math.round(chanceMax));
    }

    public double expected() {
        return fixedMin + (fixedMax - fixedMin) / 2d + (chanceMin + chanceMax) / 2d;
    }

    public boolean approximate() {
        return fixedMin != fixedMax || chanceMax > 0;
    }

    public OutputEstimate plus(OutputEstimate other) {
        return new OutputEstimate(MathUtils.saturatedAddNonNegative(fixedMin, other.fixedMin),
                MathUtils.saturatedAddNonNegative(fixedMax, other.fixedMax), chanceMin + other.chanceMin,
                chanceMax + other.chanceMax);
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

    /** Guaranteed counts stay integral even above the exact integer range of a double. */
    public static OutputEstimate of(Content output, long runs, int ticks, double probability) {
        var range = output.range();
        long min = range == null ? output.amount() :
                MathUtils.saturatedMultiplyNonNegative(range.getMinValue(), output.units);
        long max = range == null ? min : MathUtils.saturatedMultiplyNonNegative(range.getMaxValue(), output.units);
        if (probability < 1) {
            double scale = probability * runs * ticks;
            return new OutputEstimate(0, 0, min * scale, max * scale);
        }
        long count = MathUtils.saturatedMultiplyNonNegative(runs, ticks);
        return new OutputEstimate(MathUtils.saturatedMultiplyNonNegative(min, count),
                MathUtils.saturatedMultiplyNonNegative(max, count), 0, 0);
    }
}
