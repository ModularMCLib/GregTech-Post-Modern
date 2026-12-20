package com.modularmc.gtpm.api.computation;

/**
 * A consumer allocates its jobs from one shared network budget on the level thread.
 * Grants are transient and replaced on every solve. Neither pass may move recipe inputs.
 */
public interface ComputationConsumer {

    /** Reset old grants and return the sum of complete minima accepted from the non-negative budget. */
    long allocateMinimum(long available);

    /** Return the additional amount granted to already funded work, up to the remaining budget. */
    long allocateExtra(long available);

    /** Wake recipe search when more capacity becomes available to start new work. */
    void onComputationChanged();
}
