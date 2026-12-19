package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;

import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Selects outputs per capability. Recipe color precedes endpoint type, then ordinary filter priority. */
@NullMarked
public final class OutputRoute {

    private final ObjectArrayList<IRecipeHandler<?>> handlers = new ObjectArrayList<>(2);

    public OutputRoute(List<RecipeHandlerList> ports, RecipeCapability<?> capability, int color) {
        collect(ports, capability, color);
        if (color != -1 && !capability.shouldBypassDistinct()) collect(ports, capability, -1);
    }

    private void collect(List<RecipeHandlerList> ports, RecipeCapability<?> capability, int color) {
        int ordinary = handlers.size();
        for (var port : ports) {
            if (!capability.shouldBypassDistinct() && port.getColor() != color) continue;
            for (var handler : port.getCapability(capability)) {
                if (handlers.contains(handler)) continue;
                if (handler instanceof BufferedRecipeOutput<?, ?>) handlers.add(ordinary++, handler);
                else handlers.add(handler);
            }
        }
        if (handlers.size() - ordinary > 1) {
            handlers.subList(ordinary, handlers.size()).sort(IRecipeHandler.ENTRY_COMPARATOR);
        }
    }

    /** Returns only what the selected outputs did not settle. A rejected key may try the next endpoint. */
    public List<?> transfer(GTRecipe recipe, List<?> remaining, boolean simulate) {
        for (var handler : handlers) {
            if (remaining.isEmpty()) break;
            if (handler instanceof BufferedRecipeOutput<?, ?> buffer) {
                remaining = buffer.route(remaining, simulate);
            } else {
                remaining = handler.handleRecipe(IO.OUT, recipe, remaining, simulate);
            }
        }
        return remaining;
    }

    /** Uses the same routing and simulated placement as the final delivery, trying the full amount first. */
    public static int limit(IRecipeCapabilityHolder holder, GTRecipe recipe, RecipeCapability<?> capability,
                            int limit, boolean tick) {
        var outputs = (tick ? recipe.tickOutputs : recipe.outputs).get(capability);
        if (outputs == null || outputs.isEmpty()) return limit;
        var route = new OutputRoute(holder.getCapabilitiesForIO(IO.OUT), capability, recipe.groupColor);
        if (route.handlers.isEmpty()) return 0;

        for (var output : outputs) {
            int amount = maxAmount(output);
            if (amount > 0) limit = Math.min(limit, Integer.MAX_VALUE / amount);
        }
        int low = 0;
        int trial = limit;
        var entries = new ObjectArrayList<>(outputs.size());
        while (low < limit) {
            entries.clear();
            var scale = ContentModifier.multiplier(trial);
            for (var output : outputs) entries.add(capability.copyContent(output.content, scale));
            if (route.transfer(recipe, entries, true).isEmpty()) low = trial;
            else limit = trial - 1;
            trial = limit - (limit - low) / 2;
        }
        return low;
    }

    private static int maxAmount(Content output) {
        if (output.content instanceof SizedIngredient item) {
            return item.ingredient().getCustomIngredient() instanceof IntProviderIngredient provider ?
                    provider.getCountProvider().getMaxValue() : item.count();
        }
        var fluid = (SizedFluidIngredient) output.content;
        return fluid.ingredient() instanceof IntProviderFluidIngredient provider ?
                provider.getCountProvider().getMaxValue() : fluid.amount();
    }
}
