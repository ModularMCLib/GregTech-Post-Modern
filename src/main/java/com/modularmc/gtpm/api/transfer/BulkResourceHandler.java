package com.modularmc.gtpm.api.transfer;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jetbrains.annotations.Range;
import org.jspecify.annotations.NullMarked;

/**
 * A NeoForge inventory that can transfer its full stored count in one transaction. Use on the owning
 * level thread with an open transaction. Implementations must apply the same filters and rollback
 * rules to both widths. The NeoForge entry points validate external requests before widening them.
 */
@NullMarked
public interface BulkResourceHandler<R extends Resource> extends ResourceHandler<R> {

    /**
     * Offers a nonempty resource to a valid slot. Returns the accepted count, at most {@code amount}.
     * Rejected offers leave the slot unchanged. The caller commits or rolls back the transaction.
     */
    long insert(int index, R resource, @Range(from = 0, to = Long.MAX_VALUE) long amount, TransactionContext transaction);

    /**
     * Removes up to {@code amount} of the nonempty resource from a valid slot in the caller's transaction.
     * Returns the removed count, or zero if the slot does not match or disallows extraction.
     */
    long extract(int index, R resource, @Range(from = 0, to = Long.MAX_VALUE) long amount, TransactionContext transaction);

    /**
     * Distributes a nonempty resource in slot order. Override for inventories with a different insertion order.
     * Returns the total accepted count. The caller retains ownership of the transaction.
     */
    default long insert(R resource, @Range(from = 0, to = Long.MAX_VALUE) long amount, TransactionContext transaction) {
        long inserted = 0;
        for (int i = 0; i < size() && inserted < amount; i++) {
            inserted += insert(i, resource, amount - inserted, transaction);
        }
        return inserted;
    }

    @Override
    default int insert(int index, R resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return (int) insert(index, resource, (long) amount, transaction);
    }

    @Override
    default int insert(R resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return (int) insert(resource, (long) amount, transaction);
    }

    @Override
    default int extract(int index, R resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return (int) extract(index, resource, (long) amount, transaction);
    }
}
