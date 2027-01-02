package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.IControllable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IFancyUIMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.trait.ICapabilityTrait;
import com.modularmc.gtpm.api.machine.trait.MachineTrait;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.BulkResourceHandler;

import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;
import org.jspecify.annotations.NullMarked;

import java.util.Objects;

/** A single resource type and a long count are saved and synchronized independently. */
@NullMarked
public abstract class QuantumStorageMachine extends MetaMachine implements ITieredMachine, IControllable, IFancyUIMachine {

    @Getter
    private final long maxAmount;

    @SaveField
    @SyncBoth
    protected boolean isVoiding;

    @Getter
    @SaveField
    @SyncToClient
    protected long storedAmount;

    protected QuantumStorageMachine(BlockEntityCreationInfo info, long maxAmount) {
        super(info);
        this.maxAmount = maxAmount;
    }

    protected final void contentsChanged() {
        if (!isRemote()) {
            setChanged();
            syncDataHolder.markClientSyncFieldDirty("stored");
            syncDataHolder.markClientSyncFieldDirty("storedAmount");
        }
    }

    /** Creative variants expose their configured resource without consuming it on the level thread. */
    public interface CreativeSource {

        /** Returns the nonnegative transfer limit for one output operation, including zero before configuration. */
        long outputPerCycle();
    }

    private record Contents<R extends Resource>(R resource, long amount) {}

    protected abstract class Storage<R extends Resource> extends MachineTrait implements BulkResourceHandler<R>, ICapabilityTrait {

        private final SnapshotJournal<Contents<R>> journal = new SnapshotJournal<>() {

            @Override
            protected Contents<R> createSnapshot() {
                return new Contents<>(getResource(0), storedAmount);
            }

            @Override
            protected void revertToSnapshot(Contents<R> previous) {
                storedAmount = previous.amount();
                setResource(previous.resource());
            }

            @Override
            protected void onRootCommit(Contents<R> original) {
                if (storedAmount != original.amount() || !original.resource().equals(getResource(0))) {
                    contentsChanged();
                }
            }
        };

        protected abstract void setResource(R resource);

        protected abstract boolean accepts(R resource);

        @Override
        public final IO getCapabilityIO() {
            return IO.BOTH;
        }

        @Override
        public final int size() {
            return 1;
        }

        @Override
        public final long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            if (QuantumStorageMachine.this instanceof CreativeSource creative) {
                return getResource(index).isEmpty() ? 0 : creative.outputPerCycle();
            }
            return storedAmount;
        }

        @Override
        public final long getCapacityAsLong(int index, R resource) {
            Objects.checkIndex(index, 1);
            if (!resource.isEmpty() && !isValid(index, resource)) return 0;
            return QuantumStorageMachine.this instanceof CreativeSource creative ? creative.outputPerCycle() : maxAmount;
        }

        @Override
        public final boolean isValid(int index, R resource) {
            R current = getResource(index);
            if (QuantumStorageMachine.this instanceof CreativeSource) return current.equals(resource);
            return (current.isEmpty() || current.equals(resource)) && accepts(resource);
        }

        @Override
        public final long insert(int index, R resource, long amount, TransactionContext transaction) {
            if (!isValid(index, resource)) return 0;
            if (QuantumStorageMachine.this instanceof CreativeSource) return amount;
            long accepted = Math.min(amount, maxAmount - storedAmount);
            if (accepted <= 0) return isVoiding ? amount : 0;
            journal.updateSnapshots(transaction);
            storedAmount += accepted;
            if (storedAmount == accepted) setResource(resource);
            return isVoiding ? amount : accepted;
        }

        @Override
        public final long extract(int index, R resource, long amount, TransactionContext transaction) {
            if (!resource.equals(getResource(index))) return 0;
            long extracted = Math.min(amount, getAmountAsLong(index));
            if (extracted > 0 && !(QuantumStorageMachine.this instanceof CreativeSource)) {
                journal.updateSnapshots(transaction);
                storedAmount -= extracted;
                if (storedAmount == 0) setResource(resource);
            }
            return extracted;
        }
    }
}
