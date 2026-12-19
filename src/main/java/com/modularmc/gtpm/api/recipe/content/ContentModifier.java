package com.modularmc.gtpm.api.recipe.content;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;

import com.modularmc.mmclutils.utils.MathUtils;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;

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

    /**
     * Applies this ContentModifier to all entries in the given Content map
     *
     * @param contents the content map to apply to
     * @return A new Content map that is the modified version of the argument
     */
    public Reference2ObjectMap<RecipeCapability<?>, List<Content>> applyContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        return applyContents(contents, false);
    }

    /** Per-tick modifiers leave power to the independent EU modifier. */
    public Reference2ObjectMap<RecipeCapability<?>, List<Content>> applyContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                                                                 boolean skipEU) {
        if (this == IDENTITY) return new Reference2ObjectArrayMap<>(contents);
        Reference2ObjectMap<RecipeCapability<?>, List<Content>> copyContents = new Reference2ObjectArrayMap<>(
                contents.size());
        for (var entry : contents.entrySet()) {
            var contentList = entry.getValue();
            var cap = entry.getKey();
            if (contentList != null && !contentList.isEmpty()) {
                if (skipEU && cap == EURecipeCapability.CAP) {
                    copyContents.put(cap, new ObjectArrayList<>(contentList));
                    continue;
                }
                List<Content> contentsCopy = new ObjectArrayList<>(contentList.size());
                for (Content content : contentList) {
                    contentsCopy.add(content.copy(cap, this));
                }
                copyContents.put(entry.getKey(), contentsCopy);
            }
        }
        return copyContents;
    }
}
