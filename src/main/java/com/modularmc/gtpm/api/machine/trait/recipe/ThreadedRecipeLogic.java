package com.modularmc.gtpm.api.machine.trait.recipe;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeThreadSource;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Independent recipe jobs on a single server tick subscription. All capability calls stay on the level thread.
 * Each job commits inputs before the next one searches. Only power is reserved across jobs, never parallel counts.
 * The persistent traits are fixed at construction so changing a hatch cannot shift sync identities or lose receipts.
 */
@NullMarked
public final class ThreadedRecipeLogic extends RecipeLogic {

    private final RecipeThread[] threads;
    private @Nullable RecipeThreadSource source;
    private @Nullable RecipeThread current;
    private long availableEUt = Long.MAX_VALUE;
    private boolean retryAdmission;
    @SaveField
    private long next;
    @SyncToClient
    private long enabledThreads = 1;

    /** Creates an unattached scheduler. The maximum must be identical on the client and server. */
    public ThreadedRecipeLogic(long maximum) {
        if (maximum < 2) throw new IllegalArgumentException("Multiple jobs require at least two slots");
        threads = new RecipeThread[Math.toIntExact(maximum)];
        for (int i = 0; i < threads.length; i++) threads[i] = new RecipeThread(this);
    }

    @Override
    protected List<Class<?>> validMachineClasses() {
        return List.of(WorkableMultiblockMachine.class);
    }

    @Override
    public void setMachine(MetaMachine machine) {
        super.setMachine(machine);
        for (int i = 0; i < threads.length; i++) machine.attachPersistentTrait("recipe_thread_" + i, threads[i]);
    }

    /** Resolve once per port rebuild. Null releases part references on invalidation and chunk unload. */
    public void bindSource(@Nullable WorkableMultiblockMachine machine) {
        source = null;
        if (machine == null) return;
        for (var part : machine.getParts()) {
            if (part instanceof RecipeThreadSource hatch) {
                source = hatch;
                break;
            }
        }
        if (source == null && machine instanceof RecipeThreadSource builtIn) source = builtIn;
        updateLimit();
        recipeSearchDirty = true;
    }

    private void updateLimit() {
        long limit = source == null ? 1 : Math.clamp(source.threadCount(), 1L, threads.length);
        if (enabledThreads != limit) {
            enabledThreads = limit;
            recipeSearchDirty = true;
        }
    }

    /** Active capacity plus any jobs still draining after a downgrade. Indices are zero-based. */
    public long threadCount() {
        long count = threads.length;
        while (count > enabledThreads && !threads[(int) count - 1].occupied()) count--;
        return count;
    }

    /**
     * Exposes the existing progress, recipe and waiting information for one slot. Mutations belong to the scheduler.
     */
    public RecipeLogic thread(long index) {
        return threads[Math.toIntExact(index)];
    }

    /** During admission only, caps the machine voltage seen by ordinary parallel and overclock modifiers. */
    public long availableEUt() {
        return availableEUt;
    }

    private boolean canStart(RecipeThread applicant, GTRecipe recipe) {
        if (current != applicant || applicant.occupied()) return false;
        if (source != null && source.allowsDuplicateRecipes()) return true;
        for (var thread : threads) {
            if (thread.occupied() && thread.matches(recipe)) return false;
        }
        return true;
    }

    @Override
    public void serverTick() {
        if (isSuspend() || !getWorkMachine().isWorkLogicAvailable()) {
            unsubscribeTick();
            return;
        }
        updateLimit();
        try {
            for (var thread : threads) {
                if (!thread.occupied()) continue;
                current = thread;
                thread.advance();
                if (!thread.occupied()) recipeSearchDirty = true;
                if (isSuspend()) return;
            }
        } finally {
            current = null;
        }
        // Empty inputs and duplicate recipes have explicit wake-ups. Only failed conditions need a timed retry.
        boolean poll = retryAdmission || getRLMachine().keepSubscribing();
        if (!suspendAfterFinish && (recipeSearchDirty || (poll ? getMachine().getOffsetTimer() % 5 == 0 : isIdle()))) {
            admit(null, false);
        }
        refreshStatus();
        if (isIdle() && !recipeSearchDirty && !retryAdmission && !getRLMachine().keepSubscribing()) {
            unsubscribeTick();
        }
    }

    @Override
    public void findAndHandleRecipe() {
        if (current != null || !isWorkingEnabled() || !getWorkMachine().isWorkLogicAvailable()) return;
        updateLimit();
        admit(null, false);
        refreshStatus();
    }

    @Override
    public boolean checkMatchedRecipeAvailable(GTRecipe recipe) {
        return offer(recipe, false);
    }

    @Override
    public void setupRecipe(GTRecipe prepared) {
        offer(prepared, true);
    }

    private boolean offer(GTRecipe recipe, boolean prepared) {
        if (current != null || !isWorkingEnabled() || !getWorkMachine().isWorkLogicAvailable()) return false;
        updateLimit();
        boolean accepted = admit(recipe, prepared);
        refreshStatus();
        return accepted;
    }

    private boolean admit(@Nullable GTRecipe requested, boolean prepared) {
        recipeSearchDirty = false;
        failureReasons.clear();
        long count = enabledThreads;
        long first = Math.floorMod(next, count);
        boolean admitted = false;
        boolean budgetReady = false;
        try {
            for (long offset = 0; offset < count; offset++) {
                long index = first + offset;
                if (index >= count) index -= count;
                var thread = threads[(int) index];
                if (thread.occupied() || thread.isSuspend()) continue;
                if (!budgetReady) {
                    long budget = ((WorkableMultiblockMachine) getMachine()).getRecipePowerBudget();
                    for (var job : threads) budget = Math.max(0, budget - job.reservedEUt());
                    availableEUt = budget;
                    budgetReady = true;
                }
                current = thread;
                if (!thread.start(requested, prepared)) {
                    // A failed search leaves the same ports, power and occupied recipe IDs for every free slot.
                    failureReasons.addAll(thread.getFailureReasonsMap().values());
                    break;
                }
                availableEUt -= thread.reservedEUt();
                next = index + 1 == count ? 0 : index + 1;
                admitted = true;
                if (requested != null || !isWorkingEnabled()) break;
            }
        } finally {
            current = null;
            availableEUt = Long.MAX_VALUE;
        }
        if (requested == null) retryAdmission = !failureReasons.isEmpty();
        return admitted;
    }

    private void refreshStatus() {
        boolean working = false;
        boolean waiting = false;
        boolean stopped = false;
        waitingReason = null;
        for (var job : threads) {
            if (!job.occupied()) continue;
            if (job.isWorking()) working = true;
            if (job.isSuspend()) stopped = true;
            if (job.isWaiting()) {
                waiting = true;
                if (waitingReason == null) waitingReason = job.getWaitingReason();
            }
        }
        isActive = working || waiting || stopped;
        if (isActive) failureReasons.clear();
        if (working) {
            waitingReason = null;
            setStatus(Status.WORKING);
        } else if (waiting) {
            setStatus(Status.WAITING);
        } else if (stopped || suspendAfterFinish) {
            setStatus(Status.SUSPEND);
        } else {
            setStatus(Status.IDLE);
        }
    }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        suspendAfterFinish = !enabled;
        if (enabled) {
            for (var thread : threads) {
                if (thread.isSuspend()) thread.setWorkingEnabled(true);
            }
            recipeSearchDirty = true;
        }
        refreshStatus();
        updateTickSubscription();
    }

    /** Re-forming with fewer slots must drain paid jobs. The disabled structure may not tick or start jobs. */
    @Override
    public void onStructureInvalidated() {
        unsubscribeTick();
    }

    @Override
    public void resetRecipeLogic() {
        for (var thread : threads) thread.resetRecipeLogic();
        next = 0;
        retryAdmission = false;
        super.resetRecipeLogic();
    }

    @Override
    public void interruptRecipe() {
        if (current != null) {
            current.interruptRecipe();
            return;
        }
        for (var thread : threads) {
            if (thread.occupied()) thread.interruptRecipe();
        }
        refreshStatus();
    }

    @Override
    public void markLastRecipeDirty() {
        onRecipeHandlerChanged();
    }

    /** Callbacks see their own job. Single-progress consumers outside a callback see a working job first. */
    private RecipeThread focus() {
        if (current != null) return current;
        RecipeThread selected = threads[0];
        for (var thread : threads) {
            if (thread.isWorking()) return thread;
            if (!selected.occupied() && thread.occupied()) selected = thread;
        }
        return selected;
    }

    @Override
    public @Nullable GTRecipe getLastRecipe() {
        return focus().getLastRecipe();
    }

    @Override
    public int getConsecutiveRecipes() {
        return focus().getConsecutiveRecipes();
    }

    @Override
    public long getTotalContinuousRunningTime() {
        return focus().getTotalContinuousRunningTime();
    }

    @Override
    public int getProgress() {
        return focus().getProgress();
    }

    @Override
    public void setProgress(int progress) {
        focus().setProgress(progress);
    }

    @Override
    public int getDuration() {
        return focus().getDuration();
    }

    @Override
    public int getMaxProgress() {
        return focus().getMaxProgress();
    }

    @Override
    public double getProgressPercent() {
        return focus().getProgressPercent();
    }

    /** A persistent job. Only the owning scheduler advances it and chooses the next job. */
    @NullMarked
    private static final class RecipeThread extends RecipeLogic {

        private static final MachineTraitType<RecipeLogic> THREAD = new MachineTraitType<>(RecipeLogic.class);
        private final ThreadedRecipeLogic owner;

        // A modifier may replace the job's identity. Keep just the original key in that case.
        @SaveField
        private @Nullable GTRecipeType originType;
        @SaveField
        private @Nullable ResourceLocation originId;

        private RecipeThread(ThreadedRecipeLogic owner) {
            this.owner = owner;
        }

        @Override
        public MachineTraitType<RecipeLogic> getTraitType() {
            return THREAD;
        }

        private boolean occupied() {
            return lastRecipe != null && duration > 0;
        }

        private long reservedEUt() {
            return lastRecipe == null || progress >= duration ? 0 : lastRecipe.getInputEUt();
        }

        private void advance() {
            if (!isSuspend()) advanceRecipe();
        }

        private boolean matches(GTRecipe recipe) {
            return originType == null ? sameRecipe(lastRecipe, recipe) :
                    originType == recipe.getType() && Objects.equals(originId, recipe.id);
        }

        private static boolean sameRecipe(GTRecipe a, GTRecipe b) {
            return a.getType() == b.getType() && Objects.equals(a.id, b.id);
        }

        /** Every free slot searches the current ports. Only a running job holds a recipe. */
        private boolean start(@Nullable GTRecipe requested, boolean prepared) {
            failureReasonsMap.clear();
            if (requested != null) {
                if (!prepared) return checkMatchedRecipeAvailable(requested);
                if (!owner.canStart(this, requested)) return false;
                var job = requested.derive();
                if (!checkRecipe(job).isSuccess()) return false;
                setupRecipe(job);
                return occupied();
            }
            if (findAndStartRecipe()) return true;
            consecutiveRecipes = 0;
            return false;
        }

        @Override
        protected boolean tryStart(GTRecipe match) {
            if (!owner.canStart(this, match) || !startMatchedRecipe(match)) return false;
            if (!sameRecipe(lastRecipe, match)) {
                originType = match.getType();
                originId = match.id;
            }
            return true;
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
        public void resetRecipeLogic() {
            originType = null;
            originId = null;
            super.resetRecipeLogic();
        }

        @Override
        public void interruptRecipe() {
            super.interruptRecipe();
            if (!occupied()) releaseJob();
        }

        @Override
        public void onRecipeFinish() {
            if (finishDelivery()) releaseJob();
        }

        private void releaseJob() {
            lastRecipe = null;
            originType = null;
            originId = null;
            duration = progress = 0;
            isActive = false;
            setStatus(Status.IDLE);
        }
    }
}
