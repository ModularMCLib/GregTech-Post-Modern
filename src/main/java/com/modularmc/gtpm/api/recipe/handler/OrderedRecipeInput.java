package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Opt-in for machines whose physical port order is part of the recipe. The shared runner still owns
 * parallel limits, catalysts and chance rolls. Resolve on the owning level thread for each transfer.
 */
@NullMarked
public interface OrderedRecipeInput {

    /**
     * Returns the live handlers in physical order for this route, an empty list when none are available,
     * or null to use pooled inputs for this capability. The query must not consume resources or throw for
     * a missing port. The caller borrows the list only until this check or transfer completes.
     */
    @Nullable
    List<IRecipeHandler<?>> orderedInputs(InputRoute route, RecipeCapability<?> capability);
}
