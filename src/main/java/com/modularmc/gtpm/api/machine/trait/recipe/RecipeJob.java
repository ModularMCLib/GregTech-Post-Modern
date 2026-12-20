package com.modularmc.gtpm.api.machine.trait.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic.Status;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.RecipeRunner;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.RecipeDelivery;
import com.modularmc.gtpm.api.recipe.delivery.RecipeProducts;
import com.modularmc.gtpm.api.sync_system.SyncDataHolder;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** One paid recipe and its delivery receipt. Only the owning logic subscribes to ticks or machine events. */
@NullMarked
public final class RecipeJob implements ISyncManaged {

    private final RecipeLogic owner;
    private @Nullable SyncDataHolder syncDataHolder;

    @Getter
    @SaveField
    @SyncToClient
    private @Nullable GTRecipe lastRecipe;
    @Getter
    @SaveField
    @SyncToClient
    private long progress;
    @Getter
    @SaveField
    @SyncToClient
    private long duration;
    // A grant belongs to one server tick. Loading a job always requires a new allocation.
    private long grantedCWUt;
    @Getter
    @SaveField
    @SyncToClient
    private int consecutiveRecipes;
    @Getter
    @SaveField
    private long totalContinuousRunningTime;
    @Getter
    @SaveField
    @SyncToClient
    private Status status = Status.IDLE;
    @Getter
    @SaveField
    @SyncToClient
    private @Nullable Component waitingReason;
    @SaveField
    private int runAttempt;
    @SaveField
    private int runDelay;
    // A paid tick or final delivery may still have outstanding outputs.
    @SaveField
    private @Nullable Reference2ObjectMap<RecipeCapability<?>, List<Content>> pendingOutputs;
    @Getter
    @SaveField
    private boolean uncertainDelivery;
    // Only needed if the modifier replaced the identity of a running recipe.
    @SaveField
    private @Nullable GTRecipeType originType;
    @SaveField
    private @Nullable ResourceLocation originId;

    public RecipeJob(RecipeLogic owner) {
        this.owner = owner;
    }

    /** New vacancies do not need synchronization storage until a job is actually saved or sent. */
    @Override
    public SyncDataHolder getSyncDataHolder() {
        if (syncDataHolder == null) syncDataHolder = new SyncDataHolder(this);
        return syncDataHolder;
    }

    @Override
    public RecipeLogic getParentSyncObject() {
        return owner;
    }

    public boolean isActive() {
        return lastRecipe != null && duration > 0;
    }

    public boolean isWorking() {
        return status == Status.WORKING;
    }

    public boolean isWaiting() {
        return status == Status.WAITING;
    }

    public boolean isSuspend() {
        return status == Status.SUSPEND;
    }

    public @Nullable RecipeProducts displayedProducts() {
        return isActive() ? lastRecipe.displayedProducts() : null;
    }

    public double getProgressPercent() {
        return duration == 0 ? 0.0 : (double) progress / duration;
    }

    public void setProgress(long progress) {
        this.progress = progress;
        getSyncDataHolder().markClientSyncFieldDirty("progress");
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public void setStatus(Status value) {
        if (status == value) return;
        if (isWorking()) totalContinuousRunningTime = 0;
        if (value != Status.WAITING) waitingReason = null;
        status = value;
    }

    public void setWaiting(@Nullable Component reason) {
        setStatus(Status.WAITING);
        waitingReason = reason;
    }

    public void start(GTRecipe recipe, boolean delayed) {
        lastRecipe = recipe;
        long work = RecipeData.getLong(recipe.data, CWURecipeCapability.TOTAL_CWU);
        duration = work > 0 ? work : recipe.duration;
        grantedCWUt = 0;
        progress = 0;
        if (delayed) runDelay = Math.max(runDelay, 1);
    }

    public void rememberIdentity(GTRecipe original) {
        if (lastRecipe.getType() != original.getType() || !lastRecipe.id.equals(original.id)) {
            originType = original.getType();
            originId = original.id;
        }
    }

    public boolean matches(GTRecipe recipe) {
        return originType == null ? lastRecipe.getType() == recipe.getType() && lastRecipe.id.equals(recipe.id) :
                originType == recipe.getType() && recipe.id.equals(originId);
    }

    public long reservedEUt() {
        return isActive() && progress < duration ? lastRecipe.getInputEUt() : 0;
    }

    public boolean isResearch() {
        return lastRecipe != null && RecipeData.getLong(lastRecipe.data, CWURecipeCapability.TOTAL_CWU) > 0;
    }

    public long allocateMinimum(long available) {
        grantedCWUt = 0;
        if (isActive() && !isSuspend() && progress < duration && !hasPendingOutputs()) {
            long minimum = CWURecipeCapability.sum(lastRecipe.getTickInputContents(CWURecipeCapability.CAP));
            if (available >= minimum) grantedCWUt = minimum;
        }
        return grantedCWUt;
    }

    public long allocateExtra(long available) {
        if (grantedCWUt == 0 || !isResearch()) return 0;
        long extra = Math.min(available, Math.max(0, duration - progress - grantedCWUt));
        grantedCWUt += extra;
        return extra;
    }

    public boolean useComputation(long minimum, boolean simulate) {
        if (grantedCWUt < minimum) return false;
        if (!simulate) {
            // The regular advance credits the final unit once all tick outputs have been delivered.
            if (isResearch()) progress += Math.min(duration - progress, grantedCWUt) - 1;
            grantedCWUt = 0;
        }
        return true;
    }

    public void advance() {
        progress++;
        totalContinuousRunningTime++;
    }

    public boolean delayed() {
        if (runDelay == 0) return false;
        runDelay--;
        return true;
    }

    public boolean powerFailed() {
        runAttempt = Math.min(5, runAttempt + 1);
        runDelay = runAttempt * 60;
        return runAttempt == 5;
    }

    public void clearDelay() {
        runDelay = runAttempt = 0;
    }

    public void delivered() {
        clearDelay();
        consecutiveRecipes++;
    }

    public void clearProgress() {
        progress = duration = 0;
    }

    public void clearRecipe() {
        lastRecipe = null;
        originType = null;
        originId = null;
    }

    public void stop() {
        clearProgress();
        consecutiveRecipes = 0;
    }

    public void reset() {
        clearRecipe();
        stop();
        clearDelay();
        pendingOutputs = null;
        uncertainDelivery = false;
        if (!isSuspend()) setStatus(Status.IDLE);
    }

    public boolean hasPendingOutputs() {
        return pendingOutputs != null;
    }

    public ActionResult deliver(GTRecipe recipe, boolean tick) {
        if (uncertainDelivery) return ActionResult.FAIL_NO_REASON;
        var products = tick ? recipe.tickOutputs : recipe.outputs;
        if (pendingOutputs == null && products.isEmpty()) return ActionResult.SUCCESS;
        var machine = owner.getRLMachine();
        if (pendingOutputs == null) {
            pendingOutputs = new RecipeRunner(recipe, IO.OUT, tick, machine, false)
                    .prepareOutputs(products);
        }
        try {
            pendingOutputs = RecipeDelivery.submit(machine, recipe, pendingOutputs);
        } catch (RuntimeException exception) {
            // A foreign output can throw after committing a write. Replaying an unknown receipt duplicates products.
            uncertainDelivery = true;
            GTPM.LOGGER.error("Unconfirmed output for recipe {} at {}, suspending machine", recipe.id,
                    owner.getBlockPos(),
                    exception);
            owner.setStatus(Status.SUSPEND);
            markAsChanged();
            return ActionResult.FAIL_NO_REASON;
        }
        markAsChanged();
        if (pendingOutputs == null) return ActionResult.SUCCESS;
        var blocked = pendingOutputs.keySet().iterator().next();
        return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_out")
                .append(": ").append(blocked.getName()), blocked, IO.OUT);
    }
}
