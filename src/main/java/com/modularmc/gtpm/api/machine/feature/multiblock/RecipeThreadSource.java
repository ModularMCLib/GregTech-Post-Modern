package com.modularmc.gtpm.api.machine.feature.multiblock;

import org.jspecify.annotations.NullMarked;

/**
 * Supplies the settings of one controller's thread hatch. Thread count and recipe parallelism are independent.
 * Controllers resolve the source on formation and consult it on the server thread before admitting new work.
 * Changing either value leaves already paid work intact. Implementations must not mutate the machine during reads.
 */
@NullMarked
public interface RecipeThreadSource {

    /**
     * Returns the positive number of independent jobs the source can support, including the first job.
     * The controller may modify the count using its structure. Must not throw for a formed machine.
     */
    long threadCount();

    /**
     * Returns whether a new job may use the original recipe of another occupied slot, regardless of color or
     * parallel count. Called only during admission, with no side effects or exceptional results.
     */
    boolean allowsDuplicateRecipes();
}
