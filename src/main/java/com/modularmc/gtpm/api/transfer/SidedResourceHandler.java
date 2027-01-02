package com.modularmc.gtpm.api.transfer;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;
import java.util.function.Predicate;

/** Applies a machine face's direction and cover filters to both indexed and whole-inventory operations. */
public final class SidedResourceHandler<R extends Resource> extends DelegatingResourceHandler<R> implements BulkResourceHandler<R> {

    private final IO io;
    private final Predicate<R> input;
    private final Predicate<R> output;

    public SidedResourceHandler(List<? extends ResourceHandler<R>> handlers, IO io,
                                Predicate<R> input, Predicate<R> output) {
        this(new CombinedBulkResourceHandler<>(handlers), io, input, output);
    }

    public SidedResourceHandler(ResourceHandler<R> handler, IO io, Predicate<R> input, Predicate<R> output) {
        super(handler);
        this.io = io;
        this.input = input;
        this.output = output;
    }

    private boolean allowsInput(R resource) {
        return io.support(IO.IN) && input.test(resource);
    }

    private boolean allowsOutput(R resource) {
        return io.support(IO.OUT) && output.test(resource);
    }

    @Override
    public long insert(int index, R resource, long amount, TransactionContext transaction) {
        return allowsInput(resource) ? GTTransferUtils.insert(getDelegate(), index, resource, amount, transaction) : 0;
    }

    @Override
    public long insert(R resource, long amount, TransactionContext transaction) {
        return allowsInput(resource) ? GTTransferUtils.insert(getDelegate(), resource, amount, transaction) : 0;
    }

    @Override
    public long extract(int index, R resource, long amount, TransactionContext transaction) {
        return allowsOutput(resource) ? GTTransferUtils.extract(getDelegate(), index, resource, amount, transaction) : 0;
    }

    @Override
    public boolean isValid(int index, R resource) {
        return allowsInput(resource) && super.isValid(index, resource);
    }

    @Override
    public int insert(int index, R resource, int amount, TransactionContext transaction) {
        return allowsInput(resource) ? super.insert(index, resource, amount, transaction) : 0;
    }

    @Override
    public int insert(R resource, int amount, TransactionContext transaction) {
        return allowsInput(resource) ? super.insert(resource, amount, transaction) : 0;
    }

    @Override
    public int extract(int index, R resource, int amount, TransactionContext transaction) {
        return allowsOutput(resource) ? super.extract(index, resource, amount, transaction) : 0;
    }

    @Override
    public int extract(R resource, int amount, TransactionContext transaction) {
        return allowsOutput(resource) ? super.extract(resource, amount, transaction) : 0;
    }
}
