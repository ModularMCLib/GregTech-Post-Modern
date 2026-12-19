package com.modularmc.gtpm.api.machine.feature.multiblock;

import org.jspecify.annotations.NullMarked;

/**
 * Supplies the live scheduling policy for one formed machine. Thread count and recipe parallelism are independent.
 * Controllers resolve the source on formation and consult it on the server thread before admitting new work.
 * Changing either value leaves already paid work intact. Implementations must not mutate the machine during reads.
 */
@NullMarked
public interface RecipeThreadSource {

    /**
     * Returns the positive number of independent jobs the source can support, including the first job.
     * The controller caps it at its registered slot count. Must not throw for a formed machine.
     */
    long threadCount();

    /**
     * Returns whether a new job may use the original recipe of another occupied slot, regardless of color or
     * parallel count. Called only during admission, with no side effects or exceptional results.
     */
    boolean allowsDuplicateRecipes();
}
