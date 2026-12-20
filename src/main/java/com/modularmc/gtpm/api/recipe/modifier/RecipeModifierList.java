package com.modularmc.gtpm.api.recipe.modifier;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;

import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Represents a list of RecipeModifiers that should be applied in order
 */
@NullMarked
public final class RecipeModifierList implements RecipeModifier {

    @Getter
    private final RecipeModifier[] modifiers;

    public RecipeModifierList(RecipeModifier... modifiers) {
        this.modifiers = modifiers;
    }

    @Override
    public ModifierFunction getModifier(MetaMachine machine, GTRecipe recipe) {
        return input -> applyModifier(machine, input);
    }

    /** Feed each result directly to the next step. Never reapply the composed chain to the original recipe. */
    @Override
    public @Nullable GTRecipe applyModifier(MetaMachine machine, GTRecipe recipe) {
        var runningRecipe = recipe;
        for (RecipeModifier modifier : modifiers) {
            var func = modifier.getModifier(machine, runningRecipe);
            runningRecipe = func.apply(runningRecipe);
            if (runningRecipe == null) {
                RecipeLogic.putFailureReason(machine, recipe, func.getFailReason());
                return null;
            }
        }
        return runningRecipe;
    }
}
