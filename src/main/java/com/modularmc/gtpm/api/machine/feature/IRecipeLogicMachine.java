package com.modularmc.gtpm.api.machine.feature;

import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.jade.provider.RecipeLogicProvider;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A machine supplies its own processing limits. Recipe search reads them on the level thread
 * before starting a job. Changing a limit never resizes a job that already paid its inputs.
 */
public interface IRecipeLogicMachine extends IRecipeCapabilityHolder, IWorkLogicMachine, IVoidable {

    /**
     * RecipeType held
     */
    @NotNull
    GTRecipeType[] getRecipeTypes();

    @NotNull
    GTRecipeType getRecipeType();

    int getActiveRecipeType();

    void setActiveRecipeType(int type);

    /**
     * Recipe logic
     */
    @NotNull
    RecipeLogic getRecipeLogic();

    /** Ordinary copies per job before player limits. Excludes sub-tick overclocking and batches. */
    long getMaxParallels();

    /**
     * Total independent jobs including the first. Read formed structure state without mutating it.
     * Return at least one and call {@link RecipeLogic#refreshThreads()} after a machine-specific change.
     */
    long getMaxThreads();

    /** Single blocks share one slot and one ordinary copy unless a machine supplies more. */
    interface SingleBlock extends IRecipeLogicMachine {

        @Override
        default long getMaxParallels() {
            return 1;
        }

        @Override
        default long getMaxThreads() {
            return 1;
        }
    }

    /** Upper bound for the next job, after applying any controller setting. */
    default long getConfiguredParallelLimit() {
        return getMaxParallels();
    }

    /**
     * Prices a positive number of feasible copies during planning. Leave the input recipe untouched.
     * A machine with a special cost curve may return {@link ModifierFunction#NULL} to reject the job.
     */
    default ModifierFunction parallelModifier(GTRecipe recipe, long parallels) {
        if (parallels == 1) return ModifierFunction.IDENTITY;
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .eutMultiplier(parallels)
                .parallels(parallels)
                .build();
    }

    /** Whether a free thread may start a recipe already assigned to another thread. */
    default boolean allowsDuplicateRecipes() {
        return false;
    }

    /** Shared input power for new jobs, read only when admitting more than one job on the server. */
    default long getRecipePowerBudget() {
        return 0;
    }

    @Override
    default WorkLogic getWorkLogic() {
        return getRecipeLogic();
    }

    default GTRecipe fullModifyRecipe(GTRecipe recipe) {
        return doModifyRecipe(RecipeHelper.trimRecipeOutputs(recipe, this.getOutputLimits()));
    }

    /**
     * Override it to modify recipe on the fly e.g. applying overclock, change chance, etc
     *
     * @param recipe recipe from detected from GTRecipeType
     * @return modified recipe.
     *         null -- this recipe is unavailable
     */
    @Nullable
    default GTRecipe doModifyRecipe(GTRecipe recipe) {
        return self().getDefinition().getRecipeModifier().applyModifier(self(), recipe);
    }

    /**
     * Whether the recipe logic should keep subscribing tick logic when no recipe is available after one cycle.
     * if false. you should call {@link RecipeLogic#updateTickSubscription()} manually later to active recipe logic
     * again.
     */
    default boolean keepSubscribing() {
        return true;
    }

    /**
     * Whether the recipe logic should work or waiting for next {@link RecipeLogic#updateTickSubscription()}.
     */
    /**
     * Called in {@link RecipeLogic#setupRecipe(GTRecipe)} ()}
     */
    @Nullable
    default Component beforeWorking(@Nullable GTRecipe recipe) {
        return self().getDefinition().getBeforeWorking().apply(this, recipe);
    }

    /**
     * Called per tick in {@link RecipeLogic#handleRecipeWorking()}
     */
    default boolean onWorking() {
        return self().getDefinition().getOnWorking().test(this);
    }

    /**
     * Called per tick in {@link RecipeLogic#handleRecipeWorking()}
     */
    default void onWaiting() {
        self().getDefinition().getOnWaiting().accept(this);
    }

    /**
     * Called in {@link RecipeLogic#onRecipeFinish()} before outputs are produced
     */
    default void afterWorking() {
        self().getDefinition().getAfterWorking().accept(this);
    }

    /**
     * Whether progress decrease when machine is waiting for pertick ingredients. (e.g. lack of EU)
     */
    default boolean regressWhenWaiting() {
        return self().getDefinition().isRegressWhenWaiting();
    }

    /**
     * Controls single-slot restarts after delivery. Independent jobs always search the live inputs.
     *
     * @return true to reapply modifiers to the original recipe, false to retry the previous modified job
     */
    default boolean alwaysTryModifyRecipe() {
        // make it *always* do overclock and parallel so that the machine doesn't get stuck running a lower-tier recipe
        // in any possible scenario.
        return true;
    }

    default boolean shouldWorkingPlaySound() {
        return GTPMConfigHolder.INSTANCE.machines.machineSounds &&
                (!(self() instanceof IMufflableMachine mufflableMachine) || !mufflableMachine.isMuffled());
    }

    /**
     * Display recipe voltage used by {@link RecipeLogicProvider}
     */

    default long getDisplayRecipeVoltage() {
        return -1;
    }

    //////////////////////////////////////
    // ******* IWorkable ********//
    //////////////////////////////////////
    @Override
    default int getProgress() {
        return getRecipeLogic().getProgress();
    }

    @Override
    default int getMaxProgress() {
        return getRecipeLogic().getMaxProgress();
    }
}
