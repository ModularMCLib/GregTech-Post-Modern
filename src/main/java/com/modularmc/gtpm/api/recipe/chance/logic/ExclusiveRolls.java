package com.modularmc.gtpm.api.recipe.chance.logic;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;

import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongArrayMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** A single mutually exclusive choice per recipe run. The unused part of the probability space is a miss. */
@NullMarked
public final class ExclusiveRolls {

    private final Int2IntLinkedOpenHashMap weights = new Int2IntLinkedOpenHashMap(2);
    private int total;

    private ExclusiveRolls() {}

    /** Each explicitly named branch participates once, even when its members span multiple capabilities. */
    public static ExclusiveRolls groups(Reference2ObjectMap<RecipeCapability<?>, List<Content>> stage) {
        var choices = new ExclusiveRolls();
        for (var entries : stage.values()) {
            for (var entry : entries) {
                var group = entry.group;
                if (group != null && !choices.weights.containsKey(group.id()))
                    choices.add(group.id(), group.chance());
            }
        }
        return choices;
    }

    /** For a flat XOR list each entry defines a branch with a guaranteed member. */
    public static ExclusiveRolls alternatives(GTRecipe recipe, List<Content> entries) {
        var choices = new ExclusiveRolls();
        for (int i = 0; i < entries.size(); i++) {
            choices.add(i, weight(recipe, entries.get(i)));
        }
        return choices;
    }

    /** Convert one implicit branch to the same probability scale for simulation and display. */
    public static int weight(GTRecipe recipe, Content entry) {
        return (int) Math.round((double) recipe.boostedChance(entry) * ChanceLogic.getMaxChancedValue() /
                entry.maxChance);
    }

    private void add(int id, int weight) {
        weights.put(id, weight);
        total += weight;
    }

    public int denominator() {
        return Math.max(total, ChanceLogic.getMaxChancedValue());
    }

    /** Sample each branch from the remaining runs. Cost depends on branch count, even at large parallels. */
    public Int2LongMap draw(long runs) {
        var selected = new Int2LongArrayMap(weights.size());
        int space = denominator();
        for (var it = weights.int2IntEntrySet().fastIterator(); it.hasNext() && runs > 0;) {
            var option = it.next();
            int weight = option.getIntValue();
            long hits = UnitChance.sample(GTValues.RNG, runs, weight, space);
            selected.put(option.getIntKey(), hits);
            runs -= hits;
            space -= weight;
        }
        return selected;
    }
}
