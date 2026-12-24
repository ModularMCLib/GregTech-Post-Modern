package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.TabsWidget;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.multiblock.part.TieredIOPartMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine;
import com.modularmc.gtpm.integration.ae2.machine.trait.GridNodeHolder;

import net.minecraft.core.Direction;

import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Objects;

/** Shared lifecycle for fixed-direction ME parts. A proxy never creates or advertises an AE node. */
public abstract class MEPartMachine extends TieredIOPartMachine {

    @SaveField
    private final @Nullable GridNodeHolder nodeHolder;
    @Getter
    @SyncToClient
    protected boolean isOnline;
    protected final IActionSource actionSource;
    private @Nullable TickableSubscription networkTick;

    protected MEPartMachine(BlockEntityCreationInfo info, IO io) {
        super(info, io);
        nodeHolder = this instanceof IGridConnectedMachine connected ? attachTrait(new GridNodeHolder(connected)) :
                null;
        actionSource = IActionSource.ofMachine(() -> getMainNode().getNode());
    }

    public final IManagedGridNode getMainNode() {
        return Objects.requireNonNull(nodeHolder, "A pattern proxy has no network node").getMainNode();
    }

    public void setOnline(boolean online) {
        if (isOnline == online) return;
        isOnline = online;
        updateInventorySubscription();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        updatePortColors(getPaintingColor(), false);
        if (nodeHolder != null) scheduleForNextServerTick(this::updateInventorySubscription);
    }

    @Override
    public final void onPaintingColorChanged(int color) {
        updatePortColors(color, true);
    }

    protected void updatePortColors(int color, boolean notify) {
        for (var port : getRecipeHandlers()) port.setColor(color, notify);
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        panel.attachConfigurators(new WorkingEnabledConfigurator(this));
    }

    protected final NotifiableItemStackHandler createCircuitSlot(boolean dropOnBreak) {
        return attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.NONE))
                .setFilter(IntCircuitBehaviour::isIntegratedCircuit).shouldSearchContent(false)
                .shouldDropInventoryInWorld(dropOnBreak);
    }

    @Override
    public void onUnload() {
        unsubscribe(networkTick);
        networkTick = null;
        isOnline = false;
        super.onUnload();
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        if (nodeHolder != null) getMainNode().setExposedOnSides(EnumSet.of(newFacing));
    }

    @Override
    protected void onWorkingEnabledChanged() {
        super.onWorkingEnabledChanged();
        updateInventorySubscription();
    }

    protected boolean shouldSubscribe() {
        return isWorkingEnabled() && isOnline();
    }

    protected final void updateInventorySubscription() {
        if (!(this instanceof IGridConnectedMachine connected) || isRemote()) return;
        if (shouldSubscribe()) {
            networkTick = subscribeServerTick(networkTick, connected::autoIO);
        } else {
            unsubscribe(networkTick);
            networkTick = null;
        }
    }

    /** Fixed ME connections have no directional inventory page. */
    @Override
    public void attachSideTabs(TabsWidget tabs) {
        attachMachineModeTab(tabs);
    }

    @Override
    public int tintColor(int index) {
        return index == 9 ? getRealColor() : -1;
    }
}
