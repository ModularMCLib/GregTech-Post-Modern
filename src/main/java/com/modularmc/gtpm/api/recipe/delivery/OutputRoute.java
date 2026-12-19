package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Selects outputs per capability. Recipe color precedes endpoint type, then ordinary filter priority. */
@NullMarked
public final class OutputRoute {

    private final ObjectArrayList<IRecipeHandler<?>> handlers = new ObjectArrayList<>(2);

    private final @Nullable OutputRoute @Nullable [] layers;

    public static OutputRoute select(IRecipeCapabilityHolder holder, GTRecipe recipe, RecipeCapability<?> capability) {
        if (holder instanceof LayeredRecipeOutput machine) {
            var layers = machine.outputLayers(recipe, capability);
            if (layers != null) return new OutputRoute(recipe, layers, capability);
        }
        return new OutputRoute(holder.getCapabilitiesForIO(IO.OUT), capability, recipe.groupColor);
    }

    private OutputRoute(GTRecipe recipe, List<RecipeHandlerList> ports, RecipeCapability<?> capability) {
        layers = new OutputRoute[ports.size()];
        for (int i = 0; i < ports.size(); i++) {
            var port = ports.get(i);
            if (port != RecipeHandlerList.NO_DATA) {
                layers[i] = new OutputRoute(List.of(port), capability, recipe.groupColor);
            }
        }
    }

    public OutputRoute(List<RecipeHandlerList> ports, RecipeCapability<?> capability, int color) {
        layers = null;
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

    /** Projects the candidate once per original entry, preserving layer numbers even for zero-yield rolls. */
    boolean fits(GTRecipe recipe, RecipeCapability<?> capability, List<Content> products, boolean tick,
                 int multiplier) {
        if (layers != null) {
            if (layers.length == 0) return false;
            for (int i = 0; i < products.size(); i++) {
                var product = products.get(i);
                int index = product.outputLayer < 0 ? i : product.outputLayer;
                var destination = index < layers.length ? layers[index] : null;
                if (destination == null) {
                    if (product.outputLayer >= 0) return false;
                } else if (!destination.fits(recipe, capability, List.of(product), tick, multiplier)) {
                    return false;
                }
            }
            return true;
        }
        // No quantity conversion or capacity probe is needed for keys accepted by the first buffer.
        if (!handlers.isEmpty() && handlers.getFirst() instanceof BufferedRecipeOutput<?, ?> buffer &&
                buffer.deposit(products, true).isEmpty())
            return true;
        ObjectArrayList<Content> maxima = null;
        for (int i = 0; i < products.size(); i++) {
            var product = products.get(i);
            var maximum = RecipeDelivery.maximum(recipe, capability, product, tick, multiplier);
            if (maxima == null) {
                if (maximum == product) continue;
                maxima = new ObjectArrayList<>(products.size());
                for (int j = 0; j < i; j++) maxima.add(products.get(j));
            }
            if (maximum != null) maxima.add(maximum);
        }
        return transfer(recipe, maxima == null ? products : maxima, true).isEmpty();
    }

    /** Returns only what the selected outputs did not settle. A rejected key may try the next endpoint. */
    List<Content> transfer(GTRecipe recipe, List<Content> remaining, boolean simulate) {
        if (layers != null) return transferLayers(layers, recipe, remaining);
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

    private static List<Content> transferLayers(@Nullable OutputRoute[] layers, GTRecipe recipe,
                                                List<Content> products) {
        if (layers.length == 0) return products;
        // Guaranteed and extra chance rolls of one product must reach their ME buffer in a single deposit.
        var byLayer = new Int2ObjectLinkedOpenHashMap<ObjectArrayList<Content>>(products.size());
        for (int i = 0; i < products.size(); i++) {
            var product = products.get(i);
            int index = product.outputLayer < 0 ? i : product.outputLayer;
            byLayer.computeIfAbsent(index, ignored -> new ObjectArrayList<>(1)).add(product);
        }
        ObjectArrayList<Content> pending = null;
        for (var it = byLayer.int2ObjectEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            int index = entry.getIntKey();
            var destination = index < layers.length ? layers[index] : null;
            var left = destination == null ? entry.getValue() : destination.transfer(recipe, entry.getValue(), false);
            if (left.isEmpty()) continue;
            if (pending == null) pending = new ObjectArrayList<>();
            for (var product : left) pending.add(product.atLayer(index));
        }
        return pending == null ? List.of() : pending;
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
        var route = select(holder, recipe, capability);
        if (route.layers == null && route.handlers.isEmpty())
            return route.fits(recipe, capability, outputs, tick, 1) ? limit : 0;
        int low = 0;
        int trial = limit;
        while (low < limit) {
            if (route.fits(recipe, capability, outputs, tick, trial)) low = trial;
            else limit = trial - 1;
            trial = limit - (limit - low) / 2;
        }
        return low;
    }
}
