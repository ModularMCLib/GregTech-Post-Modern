package com.modularmc.gtpm.api.machine.trait.recipe;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** A persistent job. Only the owning scheduler advances it and chooses the next job. */
@NullMarked
final class RecipeThread extends RecipeLogic {

    private static final MachineTraitType<RecipeLogic> THREAD = new MachineTraitType<>(RecipeLogic.class);
    private final ThreadedRecipeLogic owner;

    RecipeThread(ThreadedRecipeLogic owner) {
        this.owner = owner;
    }

    @Override
    public MachineTraitType<RecipeLogic> getTraitType() {
        return THREAD;
    }

    boolean occupied() {
        return lastRecipe != null && duration > 0;
    }

    long reservedEUt() {
        return lastRecipe == null || progress >= duration ? 0 : lastRecipe.getInputEUt();
    }

    void advance() {
        if (occupied() && !isSuspend()) advanceRecipe();
    }

    /** The previous origin is a search hint only. Each start reads the live ports, modifiers and remaining power. */
    boolean start(@Nullable GTRecipe requested, boolean prepared) {
        failureReasonsMap.clear();
        if (requested != null) {
            if (!prepared) return checkMatchedRecipeAvailable(requested);
            if (!owner.canStart(this, requested)) return false;
            var job = requested.derive();
            if (!checkRecipe(job).isSuccess()) return false;
            lastOriginRecipe = null;
            setupRecipe(job);
            return occupied();
        }
        if (!recipeDirty && lastOriginRecipe != null && checkMatchedRecipeAvailable(lastOriginRecipe)) return true;
        lastOriginRecipe = null;
        recipeDirty = false;
        var matches = searchRecipe();
        while (matches.hasNext()) {
            if (checkMatchedRecipeAvailable(matches.next())) return true;
        }
        consecutiveRecipes = 0;
        return false;
    }

    @Override
    public boolean checkMatchedRecipeAvailable(GTRecipe match) {
        return owner.canStart(this, match) && super.checkMatchedRecipeAvailable(match);
    }

    @Override
    protected ActionResult checkRecipe(GTRecipe recipe) {
        // Custom modifiers may set a fixed EU/t even when the remaining voltage is lower.
        if (recipe.getInputEUt() > owner.availableEUt()) {
            return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_in"),
                    EURecipeCapability.CAP, IO.IN);
        }
        return super.checkRecipe(recipe);
    }

    @Override
    public void onRecipeFinish() {
        if (!finishDelivery()) return;
        // Release only after confirmed delivery. Compete with the other free slots before starting again.
        lastRecipe = null;
        duration = progress = 0;
        isActive = false;
        setStatus(Status.IDLE);
    }
}
