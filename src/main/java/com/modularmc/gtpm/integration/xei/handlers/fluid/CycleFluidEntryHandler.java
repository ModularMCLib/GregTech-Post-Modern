package com.modularmc.gtpm.integration.xei.handlers.fluid;

import com.modularmc.gtpm.integration.xei.entry.fluid.FluidEntryList;
import com.modularmc.gtpm.integration.xei.handlers.CyclingResourceHandler;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class CycleFluidEntryHandler extends CyclingResourceHandler<FluidStack, FluidResource> {

    private final List<FluidEntryList> entries;

    public CycleFluidEntryHandler(List<FluidEntryList> entries) {
        super(entries.stream().map(entry -> entry == null ? List.<FluidStack>of() : entry.getStacks()).toList(), FluidStack.EMPTY);
        this.entries = entries;
    }

    public @Nullable FluidEntryList getEntry(int index) {
        return entries.get(index);
    }

    @Override
    public FluidResource getResource(int index) {
        return FluidResource.of(current(index));
    }

    @Override
    public long getAmountAsLong(int index) {
        return current(index).getAmount();
    }
}
