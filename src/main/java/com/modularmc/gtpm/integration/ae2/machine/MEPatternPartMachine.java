package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeModePart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternBufferPageElement;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** The real buffer and its proxies expose the same isolated inputs at their own entry colors. */
public abstract class MEPatternPartMachine extends MEPartMachine implements IDistinctPart, RecipeModePart {

    // Each physical entry owns this preference. A proxy never writes to the linked buffer's mode.
    @Getter
    @SaveField
    @SyncToClient
    private String recipeMode = "";

    protected MEPatternPartMachine(BlockEntityCreationInfo info) {
        super(info, IO.IN);
    }

    /** Only the inventory is shared. The entry remains the owner of routing and mode selection. */
    public abstract @Nullable MEPatternBufferPartMachine getBuffer();

    @Override
    public final void applyRecipeMode(String id) {
        recipeMode = id;
        refreshPatterns();
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        super.addedToController(controller, structureName);
        if (!isRemote()) refreshPatterns();
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        if (!isRemote() && !isRemoved()) refreshPatterns();
    }

    private void refreshPatterns() {
        var buffer = getBuffer();
        if (buffer != null) buffer.queuePatternSync();
    }

    @Override
    public final int getPageWidth() {
        return MEPatternBufferPageElement.WIDTH;
    }

    @Override
    public final int getPageHeight() {
        var buffer = getBuffer();
        return buffer == null ? 70 :
                Math.max(70, MEPatternBufferPageElement.height(buffer.getPatternInventory().getSlots()));
    }

    @Override
    public final UIElement createUIWidget(FancyMachineUIWidget shell) {
        var buffer = getBuffer();
        if (buffer == null) return new UIElement();
        return new MEPatternBufferPageElement(buffer, shell.getOpeningPlayer().level(), shell.getHolder(buffer), this);
    }

    @Override
    public final void attachConfigurators(ConfiguratorPanel panel) {
        var buffer = getBuffer();
        if (buffer != null) buffer.attachBufferConfigurators(panel);
    }

    @Override
    public final boolean isDistinct() {
        return true;
    }

    @Override
    public final void setDistinct(boolean distinct) {
        // Pattern routes are intrinsically distinct, including when a controller toggles its ordinary buses.
    }

    @Override
    protected final void updatePortColors(int color, boolean notify) {
        // Pattern ports read the entry color directly, including those backed by a remote buffer.
        if (notify) refreshRecipePorts();
    }

    protected final void refreshRecipePorts() {
        for (var controller : getControllers()) {
            if (controller instanceof WorkableMultiblockMachine machine) machine.refreshRecipePorts();
        }
    }
}
