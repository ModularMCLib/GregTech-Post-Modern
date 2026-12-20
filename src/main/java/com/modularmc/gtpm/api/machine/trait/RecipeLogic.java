package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeThreadSource;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.machine.trait.recipe.RecipeJob;
import com.modularmc.gtpm.api.machine.trait.recipe.RecipeSchedule;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.delivery.LayeredRecipeOutput;
import com.modularmc.gtpm.api.recipe.delivery.RecipeProducts;
import com.modularmc.gtpm.api.recipe.lookup.RecipeSearch;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.sound.AutoReleasedSound;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.cover.MachineControllerCover;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public class RecipeLogic extends WorkLogic {

    public static final MachineTraitType<RecipeLogic> TYPE = new MachineTraitType<>(RecipeLogic.class, false);

    @Override
    public MachineTraitType<RecipeLogic> getTraitType() {
        return TYPE;
    }

    public static final EnumProperty<WorkLogic.Status> STATUS_PROPERTY = GTMachineModelProperties.RECIPE_LOGIC_STATUS;

    @SaveField
    @SyncToClient
    @RerenderOnChanged
    protected boolean isActive;

    @Getter
    @SyncToClient
    protected final List<Component> failureReasons = new ObjectArrayList<>();

    @Getter
    protected final Object2ObjectOpenHashMap<ResourceLocation, Component> failureReasonsMap = new Object2ObjectOpenHashMap<>();

    @SaveField
    @SyncToClient
    protected final RecipeJob first = new RecipeJob(this);
    @SaveField
    @SyncToClient
    private @Nullable RecipeSchedule schedule;
    private RecipeJob current = first;
    private @Nullable RecipeThreadSource threadSource;
    private boolean threadsDirty = true;

    /** Only single-thread operation may reuse an unmodified recipe. */
    @Nullable
    @Getter
    @SaveField
    private GTRecipe lastOriginRecipe;
    @Getter(onMethod_ = @VisibleForTesting)
    protected boolean recipeDirty;
    protected boolean recipeSearchDirty;
    protected @Nullable Object workingSound;
    private boolean handlingRecipeSearch;
    private boolean retrySearch;
    private boolean delayHandlerTriggeredSetup;

    public IRecipeLogicMachine getRLMachine() {
        return (IRecipeLogicMachine) getMachine();
    }

    @Override
    protected List<Class<?>> validMachineClasses() {
        return List.of(IRecipeLogicMachine.class);
    }

    /** Rebound as part of the normal port scan. A null source also releases unloaded hatches. */
    public void bindThreadSource(@Nullable RecipeThreadSource source) {
        threadSource = source;
        threadsDirty = true;
    }

    /**
     * Wake an idle controller. Read the new capacity after the complete structure callback, including subclass work.
     */
    public void refreshThreads() {
        threadsDirty = true;
        recipeSearchDirty = true;
        updateTickSubscription();
    }

    private void updateThreads() {
        if (handlingRecipeSearch || isRemote() || !getWorkMachine().isWorkLogicAvailable() ||
                schedule != null && schedule.running())
            return;
        threadsDirty = false;
        long supplied = threadSource == null ? 1 : threadSource.threadCount();
        long limit = Math.max(1, getRLMachine().modifyThreadCount(supplied));
        if (schedule != null) {
            schedule.limit(limit);
            if (limit == 1 && schedule.size() == 1) collapse();
        } else if (limit > 1) {
            if (!first.isActive()) first.reset();
            else if (lastOriginRecipe != null) first.rememberIdentity(lastOriginRecipe);
            lastOriginRecipe = null;
            schedule = new RecipeSchedule(this, first, limit);
            recipeSearchDirty = true;
        }
    }

    private void collapse() {
        schedule = null;
        current = first;
        recipeDirty = first.isActive();
        recipeSearchDirty = true;
    }

    /** Admission limit. A downgrade can leave more paid jobs than this until they finish. */
    public long threadCount() {
        if (threadsDirty) updateThreads();
        return schedule == null ? 1 : schedule.limit();
    }

    /** Only allocated jobs are visited by the UI. The first one always exists. */
    public long allocatedThreads() {
        return schedule == null ? 1 : schedule.size();
    }

    public boolean hasMultipleThreads() {
        return schedule != null;
    }

    /** Zero-based index below allocatedThreads(). Reading a job never allocates a slot. */
    public RecipeJob thread(long index) {
        if (index == 0) return first;
        if (schedule == null) throw new IndexOutOfBoundsException(Long.toString(index));
        return schedule.job(index);
    }

    public long availableEUt() {
        return schedule == null ? Long.MAX_VALUE : schedule.availableEUt();
    }

    private RecipeJob selected() {
        return schedule == null ? first : schedule.running() ? current : schedule.focus();
    }

    public @Nullable GTRecipe getLastRecipe() {
        return selected().getLastRecipe();
    }

    public int getConsecutiveRecipes() {
        return selected().getConsecutiveRecipes();
    }

    public long getTotalContinuousRunningTime() {
        return selected().getTotalContinuousRunningTime();
    }

    @Override
    public int getProgress() {
        var job = selected();
        // The general work interface reports integer ticks. Only very large research needs a scaled indicator.
        return job.getDuration() > Integer.MAX_VALUE ? (int) (job.getProgressPercent() * Integer.MAX_VALUE) :
                (int) job.getProgress();
    }

    public int getDuration() {
        return (int) Math.min(Integer.MAX_VALUE, selected().getDuration());
    }

    public void setProgress(int progress) {
        selected().setProgress(progress);
    }

    public double getProgressPercent() {
        return selected().getProgressPercent();
    }

    public @Nullable RecipeProducts displayedProducts() {
        return isActive() ? selected().displayedProducts() : null;
    }

    /** A receipt or a set of paid jobs survives port replacement. */
    public void onStructureInvalidated() {
        if (schedule == null && !first.hasPendingOutputs()) resetRecipeLogic();
        else unsubscribeTick();
    }

    public void resetRecipeLogic() {
        recipeDirty = false;
        recipeSearchDirty = false;
        first.reset();
        schedule = null;
        current = first;
        threadsDirty = true;
        lastOriginRecipe = null;
        isActive = false;
        retrySearch = false;
        failureReasons.clear();
        failureReasonsMap.clear();
        if (!isSuspend()) setStatus(Status.IDLE);
        updateTickSubscription();
        getSyncDataHolder().resyncAllFields();
    }

    /** The job being ticked owns the grant even when multiple recipes have identical IDs. */
    public RecipeJob currentJob() {
        return current;
    }

    /**
     * it should be called on the server side restrictively.
     */
    public RecipeManager getRecipeManager() {
        return GTPM.getMinecraftServer().getRecipeManager();
    }

    @Override
    public void serverTick() {
        if (threadsDirty) updateThreads();
        if (schedule != null) {
            tickThreads();
            return;
        }
        boolean keep = getRLMachine().keepSubscribing();
        if (!isSuspend()) {
            if (first.getLastRecipe() != null && !isIdle()) {
                advanceRecipe();
            } else if (first.getLastRecipe() != null || recipeSearchDirty || (!keep && !retrySearch) ||
                    getMachine().getOffsetTimer() % 5 == 0) {
                        findAndHandleRecipe();
                    }
        }
        if (isIdle()) {
            failureReasons.clear();
            failureReasons.addAll(failureReasonsMap.values());
        }
        if (isSuspend() ||
                isIdle() && first.getLastRecipe() == null && !keep && !recipeDirty && !recipeSearchDirty &&
                        !retrySearch) {
            unsubscribeTick();
        }
    }

    private void tickThreads() {
        if (isSuspend() || !getWorkMachine().isWorkLogicAvailable()) {
            unsubscribeTick();
            return;
        }
        schedule.advance();
        boolean keep = getRLMachine().keepSubscribing();
        if (!suspendAfterFinish &&
                (recipeSearchDirty || (retrySearch || keep) && getMachine().getOffsetTimer() % 5 == 0)) {
            dispatch(null, false);
        } else {
            refreshStatus();
        }
        if (schedule.limit() == 1 && schedule.size() == 1) collapse();
        if (isIdle() && !recipeSearchDirty && !retrySearch && !keep) unsubscribeTick();
    }

    private void refreshStatus() {
        current = first;
        RecipeJob focused = schedule.focus();
        isActive = focused.isActive();
        if (isActive) failureReasons.clear();
        waitingReason = focused.getWaitingReason();
        super.setStatus(isActive ? focused.getStatus() : suspendAfterFinish ? Status.SUSPEND : Status.IDLE);
    }

    /** The controller's callbacks and computation receipts must observe the job currently being advanced. */
    public void advance(RecipeJob job) {
        current = job;
        advanceRecipe();
        if (!job.isActive()) recipeSearchDirty = true;
    }

    protected final void advanceRecipe() {
        if (current.getProgress() < current.getDuration() && !current.delayed()) handleRecipeWorking();
        if (current.getLastRecipe() != null && current.getProgress() >= current.getDuration() && !current.isSuspend()) {
            onRecipeFinish();
        }
    }

    /** Duplicate checks use the pre-modifier identity, independent of routes and parallel counts. */
    public boolean acceptsRecipe(GTRecipe recipe) {
        return schedule == null || allowsDuplicates() || !schedule.contains(recipe);
    }

    private boolean allowsDuplicates() {
        return threadSource == null ? getRLMachine().allowsDuplicateRecipes() :
                threadSource.allowsDuplicateRecipes();
    }

    public boolean checkMatchedRecipeAvailable(GTRecipe recipe) {
        if (threadsDirty) updateThreads();
        return dispatch(recipe, false);
    }

    public void handleRecipeWorking() {
        GTRecipe recipe = current.getLastRecipe();
        assert recipe != null;
        var condition = current.hasPendingOutputs() ? ActionResult.SUCCESS :
                RecipeHelper.checkConditions(recipe, this, true);
        if (condition.isSuccess()) {
            var result = handleTickRecipe(recipe);
            if (result.isSuccess()) {
                setStatus(Status.WORKING);
                if (!getRLMachine().onWorking()) {
                    interruptRecipe();
                    return;
                }
                current.advance();
            } else {
                if (current.isUncertainDelivery()) return;
                setWaiting(result.reason());
                if (result.io() == IO.IN && result.capability() == EURecipeCapability.CAP &&
                        current.powerFailed() && getMachine() instanceof MultiblockControllerMachine) {
                    boolean prevent = false;
                    for (var cover : getMachine().getCoverContainer().getCovers()) {
                        if (cover instanceof MachineControllerCover control && control.preventPowerFail()) {
                            prevent = true;
                            break;
                        }
                    }
                    if (!prevent) {
                        current.clearDelay();
                        setStatus(Status.SUSPEND);
                    }
                }
            }
        } else {
            setWaiting(condition.reason());
        }
        if (!current.hasPendingOutputs() && (current.isWaiting() || current.isSuspend())) regressRecipe();
    }

    protected void regressRecipe() {
        if (current.getProgress() > 0 && getRLMachine().regressWhenWaiting()) current.setProgress(1);
    }

    public Iterator<GTRecipe> searchRecipe() {
        return getRLMachine().getRecipeType().searchRecipe(getRLMachine(), r -> true);
    }

    public void findAndHandleRecipe() {
        if (threadsDirty) updateThreads();
        dispatch(null, false);
    }

    /** One machine search per wake-up. Only a complete match can claim a vacancy. */
    private boolean dispatch(@Nullable GTRecipe requested, boolean prepared) {
        if (handlingRecipeSearch || !isWorkingEnabled()) return false;
        if (schedule == null) {
            if (first.isActive()) return false;
        } else if (schedule.running() || !getWorkMachine().isWorkLogicAvailable()) {
            return false;
        }

        recipeSearchDirty = false;
        retrySearch = false;
        if (schedule != null && !schedule.beginDispatch()) {
            refreshStatus();
            return false;
        }
        handlingRecipeSearch = true;
        failureReasonsMap.clear();
        try {
            if (prepared) {
                return acceptsRecipe(requested) && RecipeSearch.check(this, requested).isSuccess() &&
                        assign(requested, requested.derive());
            }

            if (schedule == null && first.getLastRecipe() != null) {
                var previous = first.getLastRecipe();
                first.clearRecipe();
                lastOriginRecipe = null;
                if (requested == null && !recipeDirty && RecipeSearch.check(this, previous).isSuccess()) {
                    setupRecipe(previous);
                    return first.isWorking();
                }
            }
            recipeDirty = false;
            var machine = getRLMachine();
            var search = requested == null ? RecipeSearch.open(machine) : RecipeSearch.of(machine, requested);
            return search != null && distribute(search, requested == null);
        } finally {
            handlingRecipeSearch = false;
            if (schedule != null) {
                schedule.endDispatch();
                refreshStatus();
                if (isIdle()) {
                    failureReasons.clear();
                    failureReasons.addAll(failureReasonsMap.values());
                }
            }
        }
    }

    private boolean distribute(RecipeSearch search, boolean fill) {
        boolean started = false;
        boolean repeat = false;
        while (true) {
            var recipe = search.next(repeat);
            if (recipe == null) {
                retrySearch |= search.isRetry();
                return started;
            }
            repeat = false;
            if (!assign(search.getOriginal(), recipe)) continue;
            started = true;
            if (schedule == null || !fill || !schedule.hasVacancy() || suspendAfterFinish) return true;
            repeat = allowsDuplicates();
        }
    }

    private boolean assign(GTRecipe original, GTRecipe recipe) {
        if (schedule != null) current = schedule.vacancy();
        setupRecipe(recipe);
        if (!current.isWorking()) {
            current = first;
            return false;
        }
        if (schedule == null) {
            lastOriginRecipe = original;
        } else {
            current.rememberIdentity(original);
            schedule.assigned(current);
            current = first;
        }
        return true;
    }

    public ActionResult handleTickRecipe(GTRecipe recipe) {
        if (current.hasPendingOutputs()) return current.deliver(recipe, true);
        if (!recipe.hasTick()) return ActionResult.SUCCESS;
        var result = RecipeHelper.consumeTickInputs(getRLMachine(), recipe);
        return result.isSuccess() ? current.deliver(recipe, true) : result;
    }

    public void setupRecipe(GTRecipe recipe) {
        if (threadsDirty) updateThreads();
        if (schedule != null && !schedule.running()) {
            dispatch(recipe, true);
            return;
        }
        if (current.hasPendingOutputs() || current.isActive() && current.getProgress() < current.getDuration()) return;
        Component failReason = getRLMachine().beforeWorking(recipe);
        if (failReason != null) {
            current.reset();
            setStatus(Status.IDLE);
            isActive = false;
            retrySearch = true;
            putFailureReason(this, recipe, failReason);
            return;
        }
        if (getRLMachine() instanceof LayeredRecipeOutput layers) recipe = layers.bindLayers(recipe);
        var handledIO = RecipeHelper.handleRecipeIO(getRLMachine(), recipe, IO.IN);
        if (handledIO.isSuccess()) {
            failureReasonsMap.clear();
            recipeDirty = false;
            current.start(recipe, delayHandlerTriggeredSetup);
            if (recipe.tickInputs.containsKey(CWURecipeCapability.CAP)) {
                var input = getMachine().getTrait(NetworkedComputationContainer.TYPE);
                if (input != null) input.admit(recipe);
            }
            setStatus(Status.WORKING);
            isActive = true;
        } else {
            setWaiting(handledIO.reason());
        }
    }

    @Override
    public void setStatus(Status status) {
        if (schedule != null && schedule.running()) {
            current.setStatus(status);
        } else {
            super.setStatus(status);
            if (schedule == null) first.setStatus(getStatus());
        }
    }

    @Override
    public void setWaiting(@Nullable Component reason) {
        current.setWaiting(reason);
        if (schedule == null) super.setWaiting(reason);
        else onWaiting();
    }

    @Override
    protected void onWaiting() {
        getRLMachine().onWaiting();
    }

    /**
     * mark current handling recipe (if exist) as dirty.
     * do not try it immediately in the next round
     */
    public void markLastRecipeDirty() {
        if (schedule == null) recipeDirty = true;
        else onRecipeHandlerChanged();
    }

    /** An active job already checks power every tick. Its own debits must not invalidate the recipe search. */
    public void onRecipePowerChanged() {
        if (isIdle() || isWaiting()) onRecipeHandlerChanged();
    }

    public void onRecipeHandlerChanged() {
        // An in-progress search already sees its own debits before preparing the next match.
        if (handlingRecipeSearch && schedule != null) return;
        requestRecipeSearch();
    }

    /** Queue the search without entering machine-specific immediate handlers during topology updates. */
    public final void requestRecipeSearch() {
        recipeSearchDirty = true;
        updateTickSubscription();
    }

    protected void findAndHandleRecipeFromHandlerChange() {
        if (handlingRecipeSearch || !isIdle() || first.getLastRecipe() != null) {
            return;
        }
        delayHandlerTriggeredSetup = true;
        try {
            findAndHandleRecipe();
        } finally {
            delayHandlerTriggeredSetup = false;
        }
    }

    @Override
    public boolean isWorkingEnabled() {
        return !isSuspend() && !isSuspendAfterFinish();
    }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        if (schedule != null) {
            suspendAfterFinish = !enabled;
            if (enabled) {
                schedule.resume();
                recipeSearchDirty = true;
            }
            refreshStatus();
            updateTickSubscription();
        } else if (!first.isUncertainDelivery()) {
            setSuspendAfterFinish(!enabled);
            if (enabled) setStatus(first.isActive() ? Status.WORKING : Status.IDLE);
        }
    }

    @Override
    public int getMaxProgress() {
        return getDuration();
    }

    public boolean isActive() {
        return isWorking() || isWaiting() || (isSuspend() && isActive);
    }

    public boolean hasCustomProgressLine() {
        return false;
    }

    /**
     * Show the customized progress line instead of the regular duration progress time in the machine display.
     * <p>
     * Must override and return {@code true} in {@link #hasCustomProgressLine()}.
     *
     * @return the customized progress line
     */
    public @Nullable Component getCustomProgressLine() {
        return null;
    }

    public void onRecipeFinish() {
        if (!finishDelivery()) return;
        if (schedule != null || suspendAfterFinish) {
            current.reset();
            setStatus(suspendAfterFinish && schedule == null ? Status.SUSPEND : Status.IDLE);
            isActive = false;
            return;
        }

        var recipe = first.getLastRecipe();
        if (getRLMachine().alwaysTryModifyRecipe()) {
            recipe = lastOriginRecipe == null ? null : getRLMachine().fullModifyRecipe(lastOriginRecipe.derive());
            if (recipe == null) markLastRecipeDirty();
        }
        if (!recipeDirty && RecipeSearch.check(this, recipe).isSuccess()) {
            setupRecipe(recipe);
        } else {
            setStatus(Status.IDLE);
            first.stop();
            isActive = false;
        }
    }

    /** Returns true exactly once per completed job, after every non-voided output has been accepted. */
    protected final boolean finishDelivery() {
        if (current.getLastRecipe() == null) return false;
        if (!current.hasPendingOutputs()) getRLMachine().afterWorking();
        if (current.getLastRecipe() == null) return false;
        var result = current.deliver(current.getLastRecipe(), false);
        if (!result.isSuccess()) {
            if (!current.isUncertainDelivery()) setWaiting(result.reason());
            return false;
        }
        current.delivered();
        return true;
    }

    /** A callback interrupts only its own job. An external interrupt applies to the whole machine. */
    public void interruptRecipe() {
        if (schedule == null || schedule.running()) {
            interruptCurrent();
        } else {
            schedule.interrupt();
            refreshStatus();
        }
    }

    public void interrupt(RecipeJob job) {
        current = job;
        interruptCurrent();
    }

    private void interruptCurrent() {
        if (current.hasPendingOutputs() || current.getLastRecipe() == null) return;
        getRLMachine().afterWorking();
        setStatus(Status.IDLE);
        current.clearProgress();
        if (schedule != null) current.clearRecipe();
    }

    //////////////////////////////////////
    // ******** MISC *********//
    //////////////////////////////////////
    @OnlyIn(Dist.CLIENT)
    public void updateSound() {
        if (isWorking() && getRLMachine().shouldWorkingPlaySound()) {
            var sound = getRLMachine().getRecipeType().getSound();
            if (workingSound instanceof AutoReleasedSound soundEntry) {
                if (soundEntry.soundEntry == sound && !soundEntry.isStopped()) {
                    return;
                }
                soundEntry.release();
                workingSound = null;
            }
            if (sound != null) {
                workingSound = sound.playAutoReleasedSound(
                        () -> getRLMachine().shouldWorkingPlaySound() && isWorking() && !getMachine().isRemoved() &&
                                getMachine().getLevel().isLoaded(getMachine().getBlockPos()) &&
                                MetaMachine.getMachine(getMachine().getLevel(), getMachine().getBlockPos()) ==
                                        getMachine(),
                        getMachine().getBlockPos(), true, 0, 1, 1);
            }
        } else if (workingSound instanceof AutoReleasedSound soundEntry) {
            soundEntry.release();
            workingSound = null;
        }
    }

    @Override
    public IGuiTexture getFancyTooltipIcon() {
        if (showFancyTooltip()) {
            return GuiTextures.INSUFFICIENT_INPUT;
        }
        return IGuiTexture.EMPTY;
    }

    @Override
    public List<Component> getFancyTooltip() {
        if (isWaiting() && waitingReason != null) {
            return List.of(waitingReason);
        }
        if (isIdle() && !failureReasons.isEmpty()) {
            return failureReasons;
        }
        return Collections.emptyList();
    }

    @Override
    public boolean showFancyTooltip() {
        return waitingReason != null || !failureReasons.isEmpty();
    }

    public static void putFailureReason(Object machine, GTRecipe recipe, Component reason) {
        if (machine instanceof IRecipeLogicMachine rlm) {
            putFailureReason(rlm.getRecipeLogic(), recipe, reason);
        }
    }

    public static void putFailureReason(RecipeLogic logic, GTRecipe recipe, Component reason) {
        var map = logic.getFailureReasonsMap();
        ResourceLocation recipeId = recipe.id;
        if (reason == ModifierFunction.DEFAULT_FAILURE) map.putIfAbsent(recipeId, reason);
        else map.put(recipeId, reason);
    }
}
