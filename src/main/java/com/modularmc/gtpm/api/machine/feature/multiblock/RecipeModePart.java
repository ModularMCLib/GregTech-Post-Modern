package com.modularmc.gtpm.api.machine.feature.multiblock;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A multiblock input with its own recipe type. The physical entry owns the saved, client-synced
 * recipeMode string, even when several entries draw from one inventory. An empty ID leaves the
 * choice to the input or controller. Read the attached controllers on the owning level thread.
 */
@NullMarked
public interface RecipeModePart extends IMultiPart {

    /** Shared empty result for a detached part. */
    GTRecipeType[] NO_MODES = {};

    /** Returns the saved registry ID, or an empty string for automatic selection. */
    String getRecipeMode();

    /** Stores a validated ID on the server and refreshes any part-specific recipe sources. */
    void applyRecipeMode(String id);

    /** Borrows the primary controller's type list. Detached inputs have no selectable types. */
    default GTRecipeType[] availableModes() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) return machine.getRecipeTypes();
        }
        return NO_MODES;
    }

    /** Resolves the current choice against live types, returning null for automatic or unavailable modes. */
    default @Nullable GTRecipeType selectedMode() {
        String id = getRecipeMode();
        return id.isEmpty() ? null : resolveMode(id);
    }

    private @Nullable GTRecipeType resolveMode(String id) {
        for (var type : availableModes()) {
            if (type.registryName.toString().equals(id)) return type;
        }
        return null;
    }

    /** Revalidate after the controller list changes, keeping the saved choice across an unload. */
    default void validateRecipeMode() {
        if (!getRecipeMode().isEmpty() && selectedMode() == null) selectRecipeMode("");
    }

    /** Creates a distinct input for a single-inventory part. Slot-based parts supply their own ports. */
    default RecipeHandlerList createModeInput(IO io, Iterable<IRecipeHandler<?>> handlers) {
        var port = new RecipeHandlerList(io) {

            @Override
            public @Nullable GTRecipeType recipeType() {
                return selectedMode();
            }

            @Override
            public boolean isDistinct() {
                return true;
            }
        };
        port.addHandlers(handlers);
        return port;
    }

    /** Accepts a supported type or the empty ID on the server. Malformed and stale choices are ignored. */
    @RPCMethod
    default void selectRecipeMode(String id) {
        if (self().isRemote() || id.length() > 256 || id.equals(getRecipeMode())) return;
        if (!id.isEmpty() && resolveMode(id) == null) return;
        applyRecipeMode(id);
        invalidateMatches();
    }

    /** Queues a fresh search for each owner without changing its active type or interrupting a paid job. */
    default void invalidateMatches() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) {
                var logic = machine.getRecipeLogic();
                logic.markLastRecipeDirty();
                logic.requestRecipeSearch();
            }
        }
    }
}
