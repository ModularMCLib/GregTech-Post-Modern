package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.recipe.content.Content;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Reads item or fluid quantities larger than one sized ingredient without splitting a logical request.
 * The owning level thread calls this only for resolved demands. All entries compete for the same stock.
 */
@NullMarked
public interface BulkRecipeInput {

    /**
     * Returns the unfilled amounts in request order. Simulation must reserve stock across the whole call
     * without writing it. Execution debits only what was available. The borrowed list is read-only and
     * contains no nulls. Shortage is a normal result, never an exception.
     */
    List<Content> extractBulk(List<Content> demands, boolean simulate);

    /** True for a reservation-only slot. It can prove non-consumable demands, never pay a consumed input. */
    default boolean catalystsOnly() {
        return false;
    }
}
