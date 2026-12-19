package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IVoidable;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.mmclutils.utils.MathUtils;

import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** A delivery contains only concrete, already rolled products. It is independent of the reusable recipe. */
@NullMarked
public final class RecipeDelivery {

    private RecipeDelivery() {}

    /** Samples only on execution. The maximum is used to reserve capacity in a simulation. */
    public static @Nullable Content resolve(Content output, boolean simulate) {
        var provider = output.range();
        if (provider == null) return output;
        int amount = simulate ? provider.getMaxValue() : provider.sample(GTValues.RNG);
        return amount <= 0 ? null : output.withAmount(MathUtils.saturatedMultiplyNonNegative(amount, output.units));
    }

    /** Checks all capabilities together before a non-persistent caller makes any writes. */
    public static ActionResult preview(IRecipeCapabilityHolder holder, GTRecipe recipe,
                                       Map<RecipeCapability<?>, List<Content>> outputs) {
        var ports = holder.getCapabilitiesForIO(IO.OUT);
        for (var entry : outputs.entrySet()) {
            var capability = entry.getKey();
            if (!capability.doMatchInRecipe() || entry.getValue().isEmpty() || canVoid(holder, capability)) continue;
            var route = new OutputRoute(ports, capability, recipe.groupColor);
            if (!route.transfer(recipe, entry.getValue(), true).isEmpty()) {
                return ActionResult.fail(null, capability, IO.OUT);
            }
        }
        return ActionResult.SUCCESS;
    }

    /**
     * Returns only the actual outstanding balances, or null once all products have been settled. A
     * saturated buffer reports no remainder. Never feed a completed capability back into a later attempt.
     */
    public static @Nullable Map<RecipeCapability<?>, List<Content>> submit(IRecipeCapabilityHolder holder,
                                                                           GTRecipe recipe,
                                                                           Map<RecipeCapability<?>, List<Content>> outputs) {
        var ports = holder.getCapabilitiesForIO(IO.OUT);
        Map<RecipeCapability<?>, List<Content>> remaining = null;
        for (var entry : outputs.entrySet()) {
            var capability = entry.getKey();
            var route = new OutputRoute(ports, capability, recipe.groupColor);
            var left = route.transfer(recipe, entry.getValue(), false);
            if (left.isEmpty() || canVoid(holder, capability)) continue;
            if (remaining == null) remaining = new Reference2ObjectArrayMap<>(outputs.size());
            remaining.put(capability, left);
        }
        return remaining;
    }

    private static boolean canVoid(IRecipeCapabilityHolder holder, RecipeCapability<?> capability) {
        return holder instanceof IVoidable machine && machine.canVoidRecipeOutputs(capability);
    }
}
