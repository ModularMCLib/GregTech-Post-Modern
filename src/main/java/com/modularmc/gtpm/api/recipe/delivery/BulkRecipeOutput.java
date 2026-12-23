package com.modularmc.gtpm.api.recipe.delivery;

import com.modularmc.gtpm.api.recipe.content.Content;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Finite output with several physical slots. The level thread supplies resolved products when any amount
 * exceeds the sized API. Simulation must share one capacity preview across all products in the call.
 */
@NullMarked
public interface BulkRecipeOutput {

    /**
     * Offers non-null fixed products of this endpoint's capability and returns all unaccepted quantities.
     * Simulation changes no storage. Execution reports actual writes and must never drop overflow.
     */
    List<Content> insertBulk(List<Content> products, boolean simulate);
}
