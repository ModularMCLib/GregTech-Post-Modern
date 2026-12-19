package com.modularmc.gtpm.api.recipe.content;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;

import com.modularmc.mmclutils.utils.MathUtils;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record ContentModifier(double multiplier, double addition) {

    public static final ContentModifier IDENTITY = new ContentModifier(1, 0);

    public static ContentModifier multiplier(double multiplier) {
        return multiplier == 1 ? IDENTITY : new ContentModifier(multiplier, 0);
    }

    public static ContentModifier addition(double addition) {
        return addition == 0 ? IDENTITY : new ContentModifier(1, addition);
    }

    public int apply(int number) {
        return (int) (number * multiplier + addition);
    }

    public long apply(long number) {
        if (number >= 0 && multiplier >= 0 && multiplier == (long) multiplier &&
                addition >= 0 && addition == (long) addition) {
            return MathUtils.saturatedAddNonNegative(MathUtils.saturatedMultiplyNonNegative(number, (long) multiplier),
                    (long) addition);
        }
        return (long) (number * multiplier + addition);
    }

    public float apply(float number) {
        return (float) (number * multiplier + addition);
    }

    public double apply(double number) {
        return number * multiplier + addition;
    }

    /** Borrow unchanged indices and entries. A modified list belongs to the returned recipe. */
    public Reference2ObjectMap<RecipeCapability<?>, List<Content>> applyContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        return applyContents(contents, false);
    }

    /** Power is calculated independently from per-tick material scaling. Null leaves the original EU/t intact. */
    public Reference2ObjectMap<RecipeCapability<?>, List<Content>> applyTickContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                                                                     @Nullable Long eut) {
        var result = applyContents(contents, true);
        if (eut != null) {
            if (result == contents) result = new Reference2ObjectArrayMap<>(contents);
            result.put(EURecipeCapability.CAP, EURecipeCapability.makeEUContent(eut));
        }
        return result;
    }

    private Reference2ObjectMap<RecipeCapability<?>, List<Content>> applyContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                                                                  boolean skipEU) {
        if (this == IDENTITY || contents.isEmpty()) return contents;
        var result = contents;
        for (var it = Reference2ObjectMaps.fastIterator(contents); it.hasNext();) {
            var entry = it.next();
            var cap = entry.getKey();
            if (skipEU && cap == EURecipeCapability.CAP) continue;
            var original = entry.getValue();
            var modified = original;
            for (int i = 0; i < original.size(); i++) {
                var content = original.get(i);
                var scaled = content.copy(cap, this);
                if (content == scaled) continue;
                if (modified == original) modified = new ObjectArrayList<>(original);
                modified.set(i, scaled);
            }
            if (modified != original) {
                if (result == contents) result = new Reference2ObjectArrayMap<>(contents);
                result.put(cap, modified);
            }
        }
        return result;
    }
}
