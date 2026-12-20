package com.modularmc.gtpm.api.machine.trait.work;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Adapts a recipe-capable host to a periodic program without starting synthetic recipes or separate tickers. */
@NullMarked
@RequiredArgsConstructor
public final class PeriodicWorkLogic<M extends MetaMachine & IRecipeLogicMachine> extends RecipeLogic {

    @SaveField
    private int runDelay;
    private final Class<M> owner;
    private final WorkProgram<? super M> program;

    @Override
    protected List<Class<?>> validMachineClasses() {
        return List.of(owner);
    }

    @Override
    public void serverTick() {
        var machine = owner.cast(getMachine());
        if (isSuspend() || !machine.isWorkLogicAvailable()) {
            unsubscribeTick();
            return;
        }
        if (runDelay > 0) {
            runDelay--;
            return;
        }
        try {
            int duration = program.duration(machine);
            if (duration < 1) throw new IllegalStateException("Non-positive program duration " + duration);
            first.setDuration(duration);
            int progress = Math.clamp(getProgress(), 0, duration - 1);
            switch (program.step(machine, progress, duration)) {
                case ADVANCE -> {
                    if (++progress == duration) finishCycle();
                    else {
                        setProgress(progress);
                        setStatus(Status.WORKING);
                    }
                }
                case COMPLETE -> finishCycle();
                case WAIT -> {
                    int retry = program.retryTicks(machine);
                    if (retry < 0) throw new IllegalStateException("Negative program retry delay " + retry);
                    setProgress(Math.clamp(program.waitingProgress(machine, progress), 0, duration));
                    setWaiting(program.waitingReason(machine));
                    if (retry == 0) unsubscribeTick();
                    else runDelay = retry - 1;
                }
                case INTERRUPT -> interruptRecipe();
            }
        } catch (RuntimeException failure) {
            GTPM.LOGGER.error("Failed to run program {} for {} at {}", program, machine.getDefinition().getId(),
                    getBlockPos(), failure);
            setStatus(Status.SUSPEND);
            markAsChanged();
        }
    }

    private void finishCycle() {
        setProgress(0);
        setStatus(suspendAfterFinish ? Status.SUSPEND : Status.WORKING);
    }

    @Override
    public void interruptRecipe() {
        setProgress(0);
        runDelay = 0;
        setStatus(suspendAfterFinish ? Status.SUSPEND : Status.IDLE);
        if (!getWorkMachine().keepSubscribing()) unsubscribeTick();
    }

    @Override
    public void onRecipeHandlerChanged() {
        runDelay = 0;
        updateTickSubscription();
    }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        boolean wasEnabled = isWorkingEnabled();
        if (enabled == wasEnabled && !suspendAfterFinish) return;
        suspendAfterFinish = false;
        setStatus(enabled ? Status.IDLE : Status.SUSPEND);
        getWorkMachine().notifyWorkingEnabledChanged(wasEnabled, enabled);
    }

    @Override
    public boolean isActive() {
        return isWorking() && (isRemote() || getWorkMachine().isWorkLogicAvailable());
    }
}
