package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.AutoStockingPart;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/** Selects full AE keys once per refresh. Only direct inputs expose a network-backed stock view. */
public abstract class MEStockingInputPartMachine extends MENormalInputPartMachine implements AutoStockingPart {

    private final ObjectHeapPriorityQueue<GenericStack> top;
    private final ObjectOpenHashSet<AEKey> retained;
    private final GenericStack[] sorted;

    @Getter
    @SaveField
    @SyncBoth
    private int minStackSize = 1;
    @Getter
    @SaveField
    @SyncBoth
    private int ticksPerCycle = 40;

    protected MEStockingInputPartMachine(BlockEntityCreationInfo info, boolean fluid, boolean stocking, int size) {
        super(info, fluid, stocking, size);
        top = new ObjectHeapPriorityQueue<>(size, Comparator.comparingLong(GenericStack::amount));
        retained = new ObjectOpenHashSet<>(size);
        sorted = new GenericStack[size];
    }

    @Override
    public final boolean isAutoPull() {
        return true;
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        super.addedToController(controller, structureName);
        if (!isRemote()) controller.scheduleForNextServerTick(this::refreshStock);
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        if (!isRemote() && !isFormed() && stocking) getSlotList().clearInventory(0);
    }

    @Override
    public final void autoIO() {
        if (getOffsetTimer() % Math.max(1, ticksPerCycle) == 0) refreshStock();
    }

    protected final void refreshStock() {
        if (!isFormed() || !isWorkingEnabled() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        var storage = grid.getStorageService().getInventory();
        refreshList(storage);
        if (!stocking) replenish(storage);
    }

    @ServerFieldNormalizer(fieldName = { "minStackSize", "ticksPerCycle" })
    private int positiveValue(int value) {
        return Math.max(1, value);
    }

    @Override
    public void setMinStackSize(int amount) {
        minStackSize = Math.max(1, amount);
    }

    @Override
    public void setTicksPerCycle(int ticks) {
        ticksPerCycle = Math.max(1, ticks);
    }

    @Override
    public StockingTarget getStockingTarget() {
        return fluid ? StockingTarget.FLUID : StockingTarget.ITEM;
    }

    public boolean testConfiguredInOtherPart(@Nullable GenericStack stack) {
        if (stack == null || isDistinct()) return false;
        for (var controller : getControllers()) {
            for (var part : controller.getParts()) {
                if (part != this && part instanceof MEStockingInputPartMachine other && other.stocking &&
                        !other.isDistinct() && other.getSlotList().hasStackInConfig(stack, false))
                    return true;
            }
        }
        return false;
    }

    protected boolean accepts(AEKey key) {
        return fluid ? key instanceof AEFluidKey : key instanceof AEItemKey;
    }

    protected long targetAmount() {
        return 1;
    }

    private void refreshList(MEStorage storage) {
        retained.clear();
        if (!stocking) {
            for (int i = 0; i < size(); i++) {
                var slot = slot(i);
                var config = slot.getConfig();
                if (config == null) continue;
                if (accepts(config.what()) && (slot.getStock() != null ||
                        storage.extract(config.what(), 1, Actionable.SIMULATE, actionSource) > 0)) {
                    retained.add(config.what());
                    slot.setConfig(new GenericStack(config.what(), targetAmount()));
                } else {
                    slot.setConfig(null);
                }
            }
        }
        int limit = size() - retained.size();
        if (limit == 0) return;
        for (var entry : storage.getAvailableStacks()) {
            AEKey key = entry.getKey();
            if (!accepts(key) || retained.contains(key) || entry.getLongValue() < Math.max(1, minStackSize)) continue;
            if (top.size() == limit && entry.getLongValue() <= top.first().amount()) continue;
            long available = storage.extract(key, entry.getLongValue(), Actionable.SIMULATE, actionSource);
            if (available < Math.max(1, minStackSize)) continue;
            var candidate = new GenericStack(key, available);
            if (stocking && testConfiguredInOtherPart(candidate)) continue;
            if (top.size() == limit) {
                if (available <= top.first().amount()) continue;
                top.dequeue();
            }
            top.enqueue(candidate);
        }
        int count = top.size();
        for (int i = count - 1; i >= 0; i--) sorted[i] = top.dequeue();
        int index = 0;
        for (int i = 0; i < size(); i++) {
            var slot = slot(i);
            if (!stocking && (slot.getConfig() != null || slot.getStock() != null)) continue;
            var candidate = index < count ? sorted[index++] : null;
            slot.setConfig(candidate == null ? null : new GenericStack(candidate.what(), targetAmount()));
            if (stocking) slot.setStock(candidate);
        }
    }
}
