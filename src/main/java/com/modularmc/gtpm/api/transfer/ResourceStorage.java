package com.modularmc.gtpm.api.transfer;

import com.modularmc.gtpm.api.sync_system.managed.ManagedStorage;

import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;

/** Resource identity is independent of the stored count. Only a single NeoForge transfer is int-sized. */
@NullMarked
public abstract class ResourceStorage<R extends Resource> implements BulkResourceHandler<R>, ManagedStorage {

    private final R empty;
    private final ObjectArrayList<Slot> slots;

    @Getter
    @Setter
    private Runnable onContentsChanged = () -> {};
    @Setter
    private Runnable changeListener = () -> {};

    protected ResourceStorage(int size, R empty) {
        this.empty = empty;
        slots = new ObjectArrayList<>(size);
        for (int i = 0; i < size; i++) slots.add(new Slot());
    }

    private record Contents<R extends Resource>(R resource, long amount) {}

    private final class Slot extends SnapshotJournal<Contents<R>> {

        private R resource = empty;
        private long amount;

        @Override
        protected Contents<R> createSnapshot() {
            return new Contents<>(resource, amount);
        }

        @Override
        protected void revertToSnapshot(Contents<R> previous) {
            resource = previous.resource();
            amount = previous.amount();
        }

        @Override
        protected void onRootCommit(Contents<R> previous) {
            if (amount != previous.amount() || !resource.equals(previous.resource())) notifyChange();
        }

        private void replace(R resource, long amount) {
            if (isInTransaction()) throw new IllegalStateException("Cannot replace a slot during a transfer");
            if (amount < 0 || amount > 0 && resource.isEmpty()) throw new IllegalArgumentException("Invalid resource amount");
            this.resource = amount == 0 ? empty : resource;
            this.amount = amount;
        }
    }

    protected abstract long getCapacity(int index, R resource);

    protected final void notifyChange() {
        changeListener.run();
        onContentsChanged.run();
    }

    protected final void replace(int index, R resource, long amount) {
        slots.get(index).replace(resource, amount);
    }

    /** Replace a complete slot outside a transaction, e.g. after a GUI edit or while loading a machine. */
    public final void set(int index, R resource, long amount) {
        var slot = slots.get(index);
        if (amount == slot.amount && resource.equals(slot.resource)) return;
        slot.replace(resource, amount);
        notifyChange();
    }

    @Override
    public final boolean isEmpty() {
        for (var slot : slots) {
            if (slot.amount != 0) return false;
        }
        return true;
    }

    public final void clear() {
        for (var slot : slots) slot.replace(empty, 0);
        notifyChange();
    }

    @Override
    public final int size() {
        return slots.size();
    }

    @Override
    public final R getResource(int index) {
        return slots.get(index).resource;
    }

    @Override
    public final long getAmountAsLong(int index) {
        return slots.get(index).amount;
    }

    @Override
    public final long getCapacityAsLong(int index, R resource) {
        return resource.isEmpty() || isValid(index, resource) ? getCapacity(index, resource) : 0;
    }

    @Override
    public long insert(int index, R resource, long amount, TransactionContext transaction) {
        var slot = slots.get(index);
        if (slot.amount != 0 && !slot.resource.equals(resource)) return 0;
        long accepted = Math.min(amount, getCapacityAsLong(index, resource) - slot.amount);
        if (accepted <= 0) return 0;
        slot.updateSnapshots(transaction);
        slot.resource = resource;
        slot.amount += accepted;
        return accepted;
    }

    @Override
    public long extract(int index, R resource, long amount, TransactionContext transaction) {
        var slot = slots.get(index);
        if (!slot.resource.equals(resource) || amount == 0) return 0;
        long extracted = Math.min(amount, slot.amount);
        slot.updateSnapshots(transaction);
        slot.amount -= extracted;
        if (slot.amount == 0) slot.resource = empty;
        return extracted;
    }
}
