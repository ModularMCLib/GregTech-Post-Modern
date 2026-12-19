package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveRolls;
import com.modularmc.gtpm.api.recipe.chance.logic.UnitChance;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.LayeredRecipeOutput;
import com.modularmc.gtpm.api.recipe.delivery.RecipeDelivery;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;

import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Executes one side of a recipe on the server thread. Real inputs are checked in full before any roll. */
@NullMarked
@RequiredArgsConstructor
public final class RecipeRunner {

    private final GTRecipe recipe;
    private final IO io;
    private final boolean isTick;
    private final IRecipeCapabilityHolder holder;
    private final boolean simulated;
    private @Nullable Int2LongMap selected;

    /** Real per-tick inputs have already been checked with their outputs by RecipeHelper.consumeTickInputs. */
    public ActionResult handle(Reference2ObjectMap<RecipeCapability<?>, List<Content>> entries) {
        if (entries.isEmpty()) return ActionResult.PASS_NO_CONTENTS;
        if (io == IO.OUT) return output(entries);
        selected = null;

        var route = recipe.getInputRoute();
        if (route == null) {
            var result = ActionResult.FAIL_NO_CAPABILITIES;
            for (var candidate : InputRoute.candidates(holder)) {
                result = input(entries, candidate, true);
                if (result.isSuccess()) {
                    recipe.bindInput(candidate);
                    return simulated ? result : input(entries, candidate, false);
                }
            }
            return result;
        }
        if (isTick && !simulated) return input(entries, route, false);
        var check = input(entries, route, true);
        if (simulated || !check.isSuccess()) return check;
        return input(entries, route, false);
    }

    private ActionResult input(Reference2ObjectMap<RecipeCapability<?>, List<Content>> entries, InputRoute route,
                               boolean preview) {
        for (var it = Reference2ObjectMaps.fastIterator(entries); it.hasNext();) {
            var entry = it.next();
            var capability = entry.getKey();
            if (!capability.doMatchInRecipe() || entry.getValue().isEmpty()) continue;
            var targets = route.targets(holder, capability);
            var contents = preview ? entry.getValue() :
                    resolve(capability, entry.getValue(), entries, targets.isOrdered());
            if (!targets.transfer(recipe, contents, preview)) return ActionResult.fail(null, capability, IO.IN);
        }
        return ActionResult.SUCCESS;
    }

    private ActionResult output(Reference2ObjectMap<RecipeCapability<?>, List<Content>> entries) {
        var check = RecipeDelivery.preview(holder, recipe, entries, isTick);
        if (simulated || !check.isSuccess()) return check;
        var remaining = RecipeDelivery.submit(holder, recipe, prepareOutputs(entries));
        return remaining == null ? ActionResult.SUCCESS :
                ActionResult.fail(null, remaining.keySet().iterator().next(), IO.OUT);
    }

    /** Fixed outputs stay shared. Only the delivery's changed lists are retained if a write must be retried. */
    public Reference2ObjectMap<RecipeCapability<?>, List<Content>> prepareOutputs(Reference2ObjectMap<RecipeCapability<?>, List<Content>> entries) {
        selected = null;
        var products = entries;
        for (var it = Reference2ObjectMaps.fastIterator(entries); it.hasNext();) {
            var entry = it.next();
            var capability = entry.getKey();
            var original = entry.getValue();
            var outputs = prepare(capability, original, entries);
            if (outputs == original && !outputs.isEmpty()) continue;
            if (products == entries) products = new Reference2ObjectArrayMap<>(entries);
            if (outputs.isEmpty()) products.remove(capability);
            else products.put(capability, outputs);
        }
        return products;
    }

    private List<Content> prepare(RecipeCapability<?> capability, List<Content> products,
                                  Reference2ObjectMap<RecipeCapability<?>, List<Content>> stage) {
        if (!capability.doMatchInRecipe() || products.isEmpty()) return List.of();
        if (products.getFirst().portIndex < 0 && holder instanceof LayeredRecipeOutput layered) {
            var layers = layered.outputLayers(recipe, capability);
            if (layers != null) products = LayeredRecipeOutput.bind(products, layers);
        }
        var rolled = resolve(capability, products, stage, false);
        ObjectArrayList<Content> sampled = null;
        for (int i = 0; i < rolled.size(); i++) {
            var value = rolled.get(i);
            var output = RecipeDelivery.resolve(value, false);
            if (sampled == null) {
                if (output == value) continue;
                sampled = new ObjectArrayList<>(rolled.size());
                for (int j = 0; j < i; j++) sampled.add(rolled.get(j));
            }
            if (output != null) sampled.add(output);
        }
        return sampled == null ? rolled : sampled;
    }

    private List<Content> resolve(RecipeCapability<?> capability, List<Content> entries,
                                  Reference2ObjectMap<RecipeCapability<?>, List<Content>> stage, boolean ordered) {
        int first = 0;
        while (first < entries.size()) {
            var value = entries.get(first);
            if (value.group != null || value.chance < value.maxChance) break;
            first++;
        }
        if (first == entries.size()) return entries;
        var resolved = new ObjectArrayList<Content>(entries.size());
        for (int i = 0; i < first; i++) resolved.add(entries.get(i));
        ObjectArrayList<Content> chanced = null;
        for (int i = first; i < entries.size(); i++) {
            var content = entries.get(i);
            if (ordered) content = content.atPort(i);
            if (content.group != null) {
                if (selected == null) selected = ExclusiveRolls.groups(stage).draw(recipe.getTotalRuns());
                var result = UnitChance.roll(GTValues.RNG, capability, content, recipe.boostedChance(content),
                        selected.get(content.group.id()));
                if (result != null) resolved.add(result);
            } else if (content.chance >= content.maxChance) {
                resolved.add(content);
            } else if (content.chance > 0 || content.tierChanceBoost > 0) {
                if (chanced == null) chanced = new ObjectArrayList<>();
                chanced.add(content);
            }
        }
        if (chanced != null) {
            var logic = recipe.getChanceLogicForCapability(capability, io, isTick);
            resolved.addAll(logic.roll(recipe, capability, chanced));
        }
        return resolved;
    }
}
