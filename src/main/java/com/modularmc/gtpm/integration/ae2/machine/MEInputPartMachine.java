package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine;
import com.modularmc.gtpm.integration.ae2.machine.trait.MEStockRequests;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot;

import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** Input parts own a local circuit. No vanilla bus inventory or side filter is allocated. */
public abstract class MEInputPartMachine extends MEPartMachine implements IGridConnectedMachine, IHasCircuitSlot {

    @Getter
    @SaveField
    @SyncToClient
    protected boolean circuitSlotEnabled = true;
    @Getter
    @SaveField
    protected final NotifiableItemStackHandler circuitInventory;

    private final @Nullable MEStockRequests requests;

    protected MEInputPartMachine(BlockEntityCreationInfo info, boolean requestCrafting) {
        super(info, IO.IN);
        circuitInventory = createCircuitSlot(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit);
        requests = requestCrafting ? new MEStockRequests() : null;
    }

    public final boolean canRequestCrafting() {
        return requests != null;
    }

    @Override
    public final void autoIO() {
        if (shouldSyncME()) refreshInputs();
    }

    protected final void refreshInputs() {
        if (!isWorkingEnabled() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        updateInputs(grid, grid.getStorageService().getInventory());
        if (requests != null) requests.update(getLevel(), grid.getCraftingService(), actionSource);
    }

    protected abstract void updateInputs(IGrid grid, MEStorage network);

    /** Collect the slot's remaining deficit after it has taken available stock. */
    protected final boolean requestMissing(ExportOnlyAESlot slot, IGrid grid) {
        if (requests == null) return false;
        var missing = slot.requestStack();
        if (missing == null || missing.amount() <= 0) return false;
        requests.add(missing.what(), missing.amount());
        return grid.getCraftingService().isRequesting(missing.what());
    }

    @Override
    public void setOnline(boolean online) {
        super.setOnline(online);
        if (!online && requests != null) requests.cancel();
    }

    @Override
    public void onUnload() {
        if (requests != null) requests.cancel();
        super.onUnload();
    }

    protected final void replenish(MEStorage network, ExportOnlyAESlot slot) {
        var excess = slot.exceedStack();
        if (excess != null) {
            returnToNetwork(network, slot, excess);
            return;
        }
        var request = slot.requestStack();
        if (request == null || request.amount() <= 0) return;
        long extracted = network.extract(request.what(), request.amount(), Actionable.MODULATE, actionSource);
        if (extracted > 0) {
            var stock = slot.getStock();
            slot.setStock(new GenericStack(request.what(), extracted + (stock == null ? 0 : stock.amount())));
        }
    }

    protected final void returnToNetwork(MEStorage storage, ExportOnlyAESlot slot, GenericStack excess) {
        long inserted = storage.insert(excess.what(), excess.amount(), Actionable.MODULATE, actionSource);
        if (inserted <= 0) return;
        long left = slot.getStock().amount() - inserted;
        slot.setStock(left > 0 ? new GenericStack(excess.what(), left) : null);
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        if (!controller.allowCircuitSlots()) {
            if (!GTPMConfigHolder.INSTANCE.machines.ghostCircuit) circuitInventory.dropInventoryInWorld();
            circuitInventory.setStackInSlot(0, ItemStack.EMPTY);
            circuitSlotEnabled = false;
        }
        super.addedToController(controller, structureName);
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        circuitSlotEnabled = controllers.stream().allMatch(MultiblockControllerMachine::allowCircuitSlots);
    }
}
