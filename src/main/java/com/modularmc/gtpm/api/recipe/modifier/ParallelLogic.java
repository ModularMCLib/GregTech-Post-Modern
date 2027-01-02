package com.modularmc.gtpm.api.recipe.modifier;

import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.function.Predicate;

@NullMarked
public final class ParallelLogic {

    /** Keeps each parallel count and its next increment exact in double-based recipe modifiers. */
    public static final long MAX_PARALLEL = 9_007_199_254_740_991L;
    private static final List<RecipeCapability<?>> SKIP_EU = List.of(EURecipeCapability.CAP);

    private ParallelLogic() {}

    /**
     * Calculates the maximum parallel amount that can be done for the given machine and recipe, up to the passed limit
     *
     * @param machine       machine to test against
     * @param recipe        recipe to test with
     * @param parallelLimit hard upper limit of parallels that can be done
     * @return The number of possible parallels, 0 if the recipe cannot be done
     */
    public static long getParallelAmount(MetaMachine machine, GTRecipe recipe, long parallelLimit) {
        return getParallelAmount(machine, recipe, parallelLimit, List.of());
    }

    private static long getParallelAmount(MetaMachine machine, GTRecipe recipe, long limit,
                                          List<RecipeCapability<?>> skip) {
        if (limit <= 1) return limit;
        if (!(machine instanceof IRecipeLogicMachine rlm)) return 1;
        if (recipe.getInputRoute() == null) {
            long best = 0;
            for (var route : InputRoute.candidates(rlm)) {
                best = Math.max(best, getParallelAmount(machine, recipe.copyFor(route), limit, skip));
                if (best == limit) break;
            }
            return best;
        }
        long available = getMaxByInput(rlm, recipe, limit, skip);
        return available == 0 ? 0 : limitByOutputMerging(rlm, recipe, available, rlm::canVoidRecipeOutputs, skip);
    }

    /**
     * @param holder        The inventories
     * @param recipe        The recipe
     * @param parallelLimit hard cap on the amount returned
     * @param capsToSkip    the capabilities to skip parallel testing
     * @return returns the amount of possible time a recipe can be made from a given input inventory
     */
    public static long getMaxByInput(IRecipeCapabilityHolder holder, GTRecipe recipe, long parallelLimit,
                                     List<RecipeCapability<?>> capsToSkip) {
        if (recipe.getInputRoute() == null) {
            long best = 0;
            for (var route : InputRoute.candidates(holder)) {
                best = Math.max(best, getMaxByInput(holder, recipe.copyFor(route), parallelLimit, capsToSkip));
                if (best == parallelLimit) break;
            }
            return best;
        }
        long minimum = parallelLimit;
        boolean checked = false;
        // Bound material probes by the shared power budget before visiting slots or AE networks.
        for (int stage = 0; stage < 2; stage++) {
            boolean tick = stage == 0;
            var inputs = tick ? recipe.tickInputs : recipe.inputs;
            for (var cap : inputs.keySet()) {
                if (!cap.doMatchInRecipe() || capsToSkip.contains(cap)) continue;
                checked = true;
                minimum = cap.getMaxParallelByInput(holder, recipe, minimum, tick);
                if (minimum == 0) {
                    RecipeLogic.putFailureReason(holder, recipe,
                            Component.translatable("gtpm.recipe_logic.insufficient_in").append(": ")
                                    .append(cap.getName()));
                    return 0;
                }
            }
        }
        if (!checked) {
            Component reason = Component.translatable("gtpm.recipe_logic.no_capabilities")
                    .append(Component.literal(": "))
                    .append(Component.translatable(IO.IN.tooltip));
            RecipeLogic.putFailureReason(holder, recipe, reason);
            return 0;
        }
        return minimum;
    }

    /**
     * @param holder        the inventories
     * @param recipe        The recipe
     * @param parallelLimit the maximum allowed amount
     * @param canVoid       predicate for what parallel limits should be ignored
     * @param capsToSkip    the capabilities to skip parallel testing
     * @return returns the amount of recipes that can be merged successfully into a given output inventory
     */
    public static long limitByOutputMerging(IRecipeCapabilityHolder holder, GTRecipe recipe, long parallelLimit,
                                            Predicate<RecipeCapability<?>> canVoid,
                                            List<RecipeCapability<?>> capsToSkip) {
        long max = parallelLimit;
        for (int stage = 0; stage < 2; stage++) {
            boolean tick = stage == 0;
            var outputs = tick ? recipe.tickOutputs : recipe.outputs;
            for (var it = Reference2ObjectMaps.fastIterator(outputs); it.hasNext();) {
                var entry = it.next();
                var cap = entry.getKey();
                if (entry.getValue().isEmpty() || !cap.doMatchInRecipe() || canVoid.test(cap) ||
                        capsToSkip.contains(cap))
                    continue;
                max = cap.limitMaxParallelByOutput(holder, recipe, max, tick);
                if (max == 0) {
                    RecipeLogic.putFailureReason(holder, recipe,
                            Component.translatable("gtpm.recipe_logic.insufficient_out").append(": ")
                                    .append(cap.getName()));
                    return 0;
                }
            }
        }
        return max;
    }

    /**
     * Calculates the maximum parallel amount that can be done for the given machine and recipe, up to the passed limit
     *
     * @param machine       machine to test against
     * @param recipe        recipe to test with
     * @param parallelLimit hard upper limit of parallels that can be done
     * @return The number of possible parallels, 0 if the recipe cannot be done
     */
    public static long getParallelAmountWithoutEU(MetaMachine machine, GTRecipe recipe, long parallelLimit) {
        return getParallelAmount(machine, recipe, parallelLimit, SKIP_EU);
    }

    /**
     * Fast parallel, the parallel amount is always the 2 times the divisor of parallelLimit.
     *
     * @param machine       recipe holder
     * @param recipe        current recipe
     * @param parallelLimit max parallel limited
     * @return Returns the number of parallels that can be done (fast calc)
     */
    public static long getParallelAmountFast(MetaMachine machine, GTRecipe recipe, long parallelLimit) {
        if (parallelLimit <= 1) return parallelLimit;
        if (!(machine instanceof IRecipeCapabilityHolder holder)) return 1;

        while (parallelLimit > 0) {
            var copied = recipe.copy(ContentModifier.multiplier(parallelLimit), false);
            if (RecipeHelper.matchRecipe(holder, copied).isSuccess() &&
                    RecipeHelper.matchTickRecipe(holder, copied).isSuccess()) {
                return parallelLimit;
            }
            parallelLimit /= 2;
        }
        return 1;
    }
}
