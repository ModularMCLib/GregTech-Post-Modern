package com.modularmc.gtpm.integration.xei.handlers;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;

/** Read-only recipe slots rotate through the alternatives supplied by the recipe viewer. */
public abstract class CyclingResourceHandler<S, R extends Resource> implements ResourceHandler<R> {

    private final List<List<S>> variants;
    private final S empty;

    protected CyclingResourceHandler(List<List<S>> variants, S empty) {
        this.variants = variants;
        this.empty = empty;
    }

    protected final S current(int index) {
        var choices = variants.get(index);
        return choices.isEmpty() ? empty : choices.get(Math.floorMod(System.currentTimeMillis() / 1000, choices.size()));
    }

    @Override
    public final int size() {
        return variants.size();
    }

    @Override
    public final long getCapacityAsLong(int index, R resource) {
        return getAmountAsLong(index);
    }

    @Override
    public final boolean isValid(int index, R resource) {
        return false;
    }

    @Override
    public final int insert(int index, R resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0;
    }

    @Override
    public final int extract(int index, R resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0;
    }
}
