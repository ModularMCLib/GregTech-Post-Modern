package com.modularmc.gtpm.api.misc.forge;

import com.modularmc.gtpm.api.item.datacomponents.LargeFluidContent;
import com.modularmc.gtpm.common.data.GTDataComponents;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import com.google.common.math.LongMath;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Predicate;

/** A cell exchanges its backing item in the caller's transaction, keeping stacked items identical. */
@NullMarked
public class FilteredFluidHandlerItemStack implements ResourceHandler<FluidResource> {

    private final ItemAccess access;
    private final Item item;
    private final long capacity;
    private final boolean allowPartialFill;
    private final Predicate<FluidStack> filter;

    public FilteredFluidHandlerItemStack(ItemAccess access, long capacity, boolean allowPartialFill,
                                         Predicate<FluidStack> filter) {
        this.access = access;
        this.item = access.getResource().getItem();
        this.capacity = capacity;
        this.allowPartialFill = allowPartialFill;
        this.filter = filter;
    }

    protected @Nullable DataComponentType<LargeFluidContent> largeComponent() {
        return capacity > Integer.MAX_VALUE ? GTDataComponents.LARGE_FLUID_CONTENT.get() : null;
    }

    protected boolean accepts(FluidResource resource) {
        return resource.test(filter);
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        Objects.checkIndex(index, size());
        return access.getResource().is(item) && accepts(resource);
    }

    @Override
    public FluidResource getResource(int index) {
        Objects.checkIndex(index, size());
        var stack = access.getResource();
        return stack.is(item) ? resource(stack) : FluidResource.EMPTY;
    }

    private FluidResource resource(ItemResource stack) {
        var large = largeComponent();
        if (large != null) {
            var content = stack.getOrDefault(large, LargeFluidContent.EMPTY);
            return content.amount() == 0 ? FluidResource.EMPTY : FluidResource.of(content.stored());
        }
        return FluidResource.of(stack.getOrDefault(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.EMPTY).copy());
    }

    private long amount(ItemResource stack) {
        var large = largeComponent();
        return large != null ?
                stack.getOrDefault(large, LargeFluidContent.EMPTY).amount() :
                stack.getOrDefault(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.EMPTY).getAmount();
    }

    @Override
    public long getAmountAsLong(int index) {
        Objects.checkIndex(index, size());
        var stack = access.getResource();
        return stack.is(item) ? LongMath.saturatedMultiply(amount(stack), access.getAmount()) : 0;
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        Objects.checkIndex(index, size());
        if (!access.getResource().is(item) || !resource.isEmpty() && !accepts(resource)) return 0;
        return LongMath.saturatedMultiply(capacity, access.getAmount());
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return transfer(index, resource, amount, true, transaction);
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return transfer(index, resource, amount, false, transaction);
    }

    private int transfer(int index, FluidResource resource, int requested, boolean fill, TransactionContext transaction) {
        Objects.checkIndex(index, size());
        TransferPreconditions.checkNonEmptyNonNegative(resource, requested);
        int count = access.getAmount();
        if (count == 0) return 0;
        var stack = access.getResource();
        if (!stack.is(item) || fill && !accepts(resource)) return 0;
        var current = resource(stack);
        if (current.isEmpty() ? !fill : !current.equals(resource)) return 0;
        long stored = amount(stack);
        long available = fill ? capacity - stored : stored;
        long moved = Math.min(requested / count, available);
        if (moved <= 0 || !allowPartialFill && moved != capacity) return 0;
        long updated = fill ? stored + moved : stored - moved;
        ItemResource result;
        var large = largeComponent();
        if (large != null) {
            result = updated == 0 ? stack.without(large) :
                    stack.with(large, new LargeFluidContent(resource.toStack(1), updated));
        } else {
            result = updated == 0 ? stack.without(GTDataComponents.FLUID_CONTENT) :
                    stack.with(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.copyOf(resource.toStack((int) updated)));
        }
        return (int) (moved * access.exchange(result, count, transaction));
    }
}
