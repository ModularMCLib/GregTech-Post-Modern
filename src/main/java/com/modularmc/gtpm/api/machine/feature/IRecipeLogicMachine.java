package com.modularmc.gtpm.api.machine.feature;

import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.jade.provider.RecipeLogicProvider;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A machine can handle recipes.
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

    /**
     * Returns the total number of recipe threads, including the first. The input is the hatch setting or one.
     * Called on the server after structure changes. Read established facts here without changing the structure.
     * Return at least one. If other machine state changes the result, call {@link RecipeLogic#refreshThreads()}.
     */
    default long modifyThreadCount(long supplied) {
        return supplied;
    }

    /** Whether built-in threads may run the same recipe. An installed hatch owns this setting instead. */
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
