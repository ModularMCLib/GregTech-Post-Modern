package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;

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
    public List<Content> transfer(GTRecipe recipe, List<Content> remaining, boolean simulate) {
        if (simulate) {
            for (var output : remaining) {
                if (output.range() == null) continue;
                var maxima = new ObjectArrayList<Content>(remaining.size());
                for (var product : remaining) {
                    var maximum = RecipeDelivery.resolve(product, true);
                    if (maximum != null) maxima.add(maximum);
                }
                remaining = maxima;
                break;
            }
        }
        for (var handler : handlers) {
            if (remaining.isEmpty()) break;
            if (handler instanceof BufferedRecipeOutput<?, ?> buffer) {
                remaining = buffer.deposit(remaining, simulate);
            } else if (handler instanceof BulkRecipeOutput bulk && needsBulk(remaining)) {
                remaining = bulk.insertBulk(remaining, simulate);
            } else {
                remaining = offerSized(handler, recipe, remaining, simulate);
            }
        }
        return remaining;
    }

    private static boolean needsBulk(List<Content> entries) {
        for (var entry : entries) if (entry.units > 1) return true;
        return false;
    }

    /** A sized-only endpoint receives at most one bounded request per product, with excess retained for later ports. */
    private static List<Content> offerSized(IRecipeHandler<?> handler, GTRecipe recipe, List<Content> entries,
                                            boolean simulate) {
        var requests = new ObjectArrayList<>(entries.size());
        ObjectArrayList<Content> pending = null;
        for (var entry : entries) {
            if (entry.units == 1) {
                requests.add(entry.content);
            } else {
                requests.add(entry.withAmount(Integer.MAX_VALUE).content);
                if (pending == null) pending = new ObjectArrayList<>();
                pending.add(entry.withAmount(entry.amount() - Integer.MAX_VALUE));
            }
        }
        var left = handler.handleRecipe(IO.OUT, recipe, requests, simulate);
        if (!left.isEmpty()) {
            if (pending == null) pending = new ObjectArrayList<>(left.size());
            for (var resource : left) pending.add(new Content(resource, 1, 1, 0));
        }
        return pending == null ? List.of() : pending;
    }

    /** Uses the same routing and simulated placement as the final delivery, trying the full amount first. */
    public static int limit(IRecipeCapabilityHolder holder, GTRecipe recipe, RecipeCapability<?> capability,
                            int limit, boolean tick) {
        var outputs = (tick ? recipe.tickOutputs : recipe.outputs).get(capability);
        if (outputs == null || outputs.isEmpty()) return limit;
        var route = new OutputRoute(holder.getCapabilitiesForIO(IO.OUT), capability, recipe.groupColor);
        if (route.handlers.isEmpty()) return 0;

        int low = 0;
        int trial = limit;
        var entries = new ObjectArrayList<Content>(outputs.size());
        while (low < limit) {
            entries.clear();
            var scale = ContentModifier.multiplier(trial);
            for (var output : outputs) entries.add(output.copyChanced(capability, scale));
            if (route.transfer(recipe, entries, true).isEmpty()) low = trial;
            else limit = trial - 1;
            trial = limit - (limit - low) / 2;
        }
        return low;
    }
}
