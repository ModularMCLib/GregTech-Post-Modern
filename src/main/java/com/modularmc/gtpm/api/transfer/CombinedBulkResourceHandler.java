package com.modularmc.gtpm.api.transfer;

import com.modularmc.gtpm.utils.GTTransferUtils;

import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Uses NeoForge's slot mapping while preserving long transfers to the underlying inventories. */
@NullMarked
public class CombinedBulkResourceHandler<R extends Resource> extends CombinedResourceHandler<R> implements BulkResourceHandler<R> {

    public CombinedBulkResourceHandler(List<? extends ResourceHandler<R>> handlers) {
        super(handlers);
    }

    @Override
    public long insert(int index, R resource, long amount, TransactionContext transaction) {
        int handler = getHandlerIndex(index);
        return GTTransferUtils.insert(getHandlerFromIndex(handler), getSlotFromIndex(index, handler), resource, amount, transaction);
    }

    @Override
    public long extract(int index, R resource, long amount, TransactionContext transaction) {
        int handler = getHandlerIndex(index);
        return GTTransferUtils.extract(getHandlerFromIndex(handler), getSlotFromIndex(index, handler), resource, amount, transaction);
    }
}
