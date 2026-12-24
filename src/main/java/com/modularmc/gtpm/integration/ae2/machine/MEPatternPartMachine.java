package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.fancy.TabsWidget;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.integration.ae2.gui.fancy.MEPatternModePage;

import org.jspecify.annotations.Nullable;

/** The real buffer and its proxies expose the same isolated inputs at their own entry colors. */
public abstract class MEPatternPartMachine extends MEPartMachine implements IDistinctPart {

    // Each physical entry owns this preference. A proxy never writes to the linked buffer's mode.
    @SaveField
    @SyncToClient
    private String recipeMode = "";

    protected MEPatternPartMachine(BlockEntityCreationInfo info) {
        super(info, IO.IN);
    }

    @Override
    public void attachSideTabs(TabsWidget tabs) {
        tabs.attachCachedSubTab(GTPM.id("me_pattern_mode"), () -> new MEPatternModePage(this));
    }

    public GTRecipeType[] availableModes() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) return machine.getRecipeTypes();
        }
        return NO_MODES;
    }

    private static final GTRecipeType[] NO_MODES = {};

    public @Nullable GTRecipeType selectedMode() {
        return recipeMode.isEmpty() ? null : resolveMode(recipeMode);
    }

    private @Nullable GTRecipeType resolveMode(String id) {
        for (var type : availableModes()) {
            if (type.registryName.toString().equals(id)) return type;
        }
        return null;
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        super.addedToController(controller, structureName);
        if (!isRemote()) {
            if (selectedMode() == null && !recipeMode.isEmpty()) selectPatternMode("");
            modeChanged();
        }
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        if (!isRemote() && !isRemoved()) modeChanged();
    }

    @RPCMethod
    public void selectPatternMode(String id) {
        if (recipeMode.equals(id) || id.length() > 256) return;
        if (!id.isEmpty() && resolveMode(id) == null) return;
        recipeMode = id;
        syncDataHolder.markClientSyncFieldDirty("recipeMode");
        onFieldWrite(false, true);
        invalidateMatches();
        modeChanged();
    }

    protected final void invalidateMatches() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) {
                var logic = machine.getRecipeLogic();
                logic.markLastRecipeDirty();
                logic.requestRecipeSearch();
            }
        }
    }

    protected abstract void modeChanged();

    @Override
    public final boolean isDistinct() {
        return true;
    }

    @Override
    public final void setDistinct(boolean distinct) {
        // Pattern routes are intrinsically distinct, including when a controller toggles its ordinary buses.
    }

    @Override
    public void onPaintingColorChanged(int color) {
        for (var controller : getControllers()) {
            if (controller instanceof WorkableMultiblockMachine machine) machine.refreshRecipePorts();
        }
    }
}
