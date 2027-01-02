package com.modularmc.gtpm.api.capability.compat;

import com.google.common.math.LongMath;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;

/** All member handlers participate in the caller's transaction in machine trait order. */
public final class EnergyStorageList implements EnergyHandler {

    private final EnergyHandler[] storages;

    public EnergyStorageList(List<EnergyHandler> storages) {
        this.storages = storages.toArray(EnergyHandler[]::new);
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int transferred = 0;
        for (var storage : storages) {
            transferred += storage.insert(amount - transferred, transaction);
            if (transferred == amount) break;
        }
        return transferred;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int transferred = 0;
        for (var storage : storages) {
            transferred += storage.extract(amount - transferred, transaction);
            if (transferred == amount) break;
        }
        return transferred;
    }

    @Override
    public long getAmountAsLong() {
        long total = 0;
        for (var storage : storages) total = LongMath.saturatedAdd(total, storage.getAmountAsLong());
        return total;
    }

    @Override
    public long getCapacityAsLong() {
        long total = 0;
        for (var storage : storages) total = LongMath.saturatedAdd(total, storage.getCapacityAsLong());
        return total;
    }
}
