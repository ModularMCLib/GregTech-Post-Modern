package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.content.SerializerLong;

import com.modularmc.mmclutils.utils.MathUtils;

import java.util.List;

public class CWURecipeCapability extends RecipeCapability<Long> {

    public final static CWURecipeCapability CAP = new CWURecipeCapability();

    public static final String TOTAL_CWU = "total_cwu";

    public static long sum(List<Content> contents) {
        long sum = 0;
        for (var entry : contents) sum = MathUtils.saturatedAddNonNegative(sum, CAP.of(entry.content));
        return sum;
    }

    protected CWURecipeCapability() {
        super("cwu", 0xFFEEEE00, false, 3, SerializerLong.INSTANCE);
    }

    @Override
    public Long copyWithModifier(Long content, ContentModifier modifier) {
        return modifier.apply(content);
    }
}
