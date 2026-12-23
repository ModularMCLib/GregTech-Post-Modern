package com.modularmc.gtpm.api.recipe.chance.logic;

import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;

import net.minecraft.network.chat.Component;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Per-capability probability rules. Explicit groups spanning items and fluids are resolved by the recipe runner. */
@NullMarked
@RequiredArgsConstructor
public abstract class ChanceLogic {

    @Getter
    private final Component translation;

    public static int getMaxChancedValue() {
        return 10_000;
    }

    /** Called only on execution. Results are concrete counts that can be retried without re-rolling. */
    public abstract List<Content> roll(GTRecipe recipe, RecipeCapability<?> cap, List<Content> entries);
}
