package com.modularmc.gtpm.api.misc.forge;

import net.neoforged.neoforge.transfer.VoidingResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.Objects;

/** A cell with no configured fluid destroys at most its configured amount per transfer. */
public class VoidFluidHandlerItemStack extends VoidingResourceHandler<FluidResource> {

    private final long capacity;

    public VoidFluidHandlerItemStack(long capacity) {
        super(FluidResource.EMPTY);
        this.capacity = capacity;
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return (int) Math.min(capacity, super.insert(index, resource, amount, transaction));
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        Objects.checkIndex(index, size());
        return capacity;
    }
}
