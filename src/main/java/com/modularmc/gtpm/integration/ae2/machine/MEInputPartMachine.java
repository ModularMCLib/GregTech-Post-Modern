package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot;

import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import lombok.Getter;

/** Input parts own a local circuit. No vanilla bus inventory or side filter is allocated. */
public abstract class MEInputPartMachine extends MEPartMachine implements IGridConnectedMachine, IHasCircuitSlot {

    @Getter
    @SaveField
    @SyncToClient
    protected boolean circuitSlotEnabled = true;
    @Getter
    @SaveField
    protected final NotifiableItemStackHandler circuitInventory;

    protected MEInputPartMachine(BlockEntityCreationInfo info) {
        super(info, IO.IN);
        circuitInventory = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.NONE))
                .setFilter(IntCircuitBehaviour::isIntegratedCircuit).shouldSearchContent(false)
                .shouldDropInventoryInWorld(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit);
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
    public void onLoad() {
        super.onLoad();
        getHandlerList().setColor(getPaintingColor());
    }

    @Override
    public void onPaintingColorChanged(int color) {
        getHandlerList().setColor(color, true);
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
