package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IVoidable;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;

import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** A delivery contains only concrete, already rolled products. It is independent of the reusable recipe. */
@NullMarked
public final class RecipeDelivery {

    private RecipeDelivery() {}

    /** Freezes random amounts before the first endpoint sees them, including when no port is currently bound. */
    public static @Nullable Content freeze(Object output) {
        if (output instanceof SizedIngredient item &&
                item.ingredient().getCustomIngredient() instanceof IntProviderIngredient ranged) {
            int count = ranged.getCountProvider().sample(GTValues.RNG);
            if (count <= 0) return null;
            output = new SizedIngredient(ranged.getInner(), count);
        } else if (output instanceof SizedFluidIngredient fluid &&
                fluid.ingredient() instanceof IntProviderFluidIngredient ranged) {
                    int amount = ranged.getCountProvider().sample(GTValues.RNG);
                    if (amount <= 0) return null;
                    output = new SizedFluidIngredient(ranged.getInner(), amount);
                }
        return new Content(output, 1, 1, 0);
    }

    /** Checks all capabilities together before a non-persistent caller makes any writes. */
    public static ActionResult preview(IRecipeCapabilityHolder holder, GTRecipe recipe,
                                       Map<RecipeCapability<?>, List<Content>> outputs) {
        var ports = holder.getCapabilitiesForIO(IO.OUT);
        for (var entry : outputs.entrySet()) {
            var capability = entry.getKey();
            if (!capability.doMatchInRecipe() || entry.getValue().isEmpty() || canVoid(holder, capability)) continue;
            var route = new OutputRoute(ports, capability, recipe.groupColor);
            if (!route.transfer(recipe, values(entry.getValue()), true).isEmpty()) {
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
            var left = route.transfer(recipe, values(entry.getValue()), false);
            if (left.isEmpty() || canVoid(holder, capability)) continue;
            if (remaining == null) remaining = new Reference2ObjectArrayMap<>(outputs.size());
            var pending = new ObjectArrayList<Content>(left.size());
            for (var resource : left) pending.add(new Content(resource, 1, 1, 0));
            remaining.put(capability, pending);
        }
        return remaining;
    }

    private static boolean canVoid(IRecipeCapabilityHolder holder, RecipeCapability<?> capability) {
        return holder instanceof IVoidable machine && machine.canVoidRecipeOutputs(capability);
    }

    private static List<Object> values(List<Content> entries) {
        if (entries.size() == 1) return List.of(entries.getFirst().content);
        var values = new ObjectArrayList<>(entries.size());
        for (var entry : entries) values.add(entry.content);
        return values;
    }
}
