package com.modularmc.gtpm.api.machine.trait.work;

import com.modularmc.gtpm.api.machine.feature.IWorkLogicMachine;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A periodic machine's business rules. A registered program may serve many instances, so mutable state belongs on
 * the machine. All callbacks run on the level thread. Only {@link #step} should consume resources or change the
 * world. The host owns progress, subscription, save fields and status. A runtime failure suspends this machine.
 */
@NullMarked
@FunctionalInterface
public interface WorkProgram<M extends IWorkLogicMachine> {

    /** Outcomes of one call. These are shared constants so a productive tick need not allocate. */
    enum Step {
        /** Advance one tick, automatically completing the cycle at its duration. */
        ADVANCE,
        /** Complete immediately, including any final side effects already performed by the program. */
        COMPLETE,
        /** Preserve the job and apply the program's waiting policy. */
        WAIT,
        /** Drop the current cycle and return to idle without running any completion action. */
        INTERRUPT
    }

    /**
     * Runs once per enabled tick outside a retry delay. Progress is zero based and strictly below duration.
     * Return a non-null outcome after applying this tick's business effects. WAIT must not charge for a failed tick.
     * Throw an exception only for a broken invariant, never for ordinary missing inputs.
     */
    Step step(M machine, int progress, int duration);

    /** Reads the current positive cycle length before a step. A one-tick program needs no timer configuration. */
    default int duration(M machine) {
        return 1;
    }

    /** On WAIT, return the retained progress from zero through the cycle length without mutating the machine. */
    default int waitingProgress(M machine, int progress) {
        return progress;
    }

    /** On WAIT, return a display reason or null for a silent wait. The host publishes the reason to clients. */
    default @Nullable Component waitingReason(M machine) {
        return null;
    }

    /**
     * On WAIT, return the number of ticks until another attempt. Zero sleeps until an explicit wake-up such as
     * a port change. Use zero only with a reliable signal. Negative delays are invalid.
     */
    default int retryTicks(M machine) {
        return 1;
    }
}
