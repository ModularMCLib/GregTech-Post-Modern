package com.modularmc.gtpm.api.transfer.fluid;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import org.jspecify.annotations.NullMarked;

import java.util.function.Predicate;

/**
 * A machine output that controls its own tanks, or delegates to their actual owner.
 * Only the level thread may initiate a transfer. Rejected contents stay at the source, even on output-only sides.
 */
@NullMarked
public interface FluidExportSource extends IFluidHandler {

    /**
     * Offers at most {@code limit} millibuckets passing {@code allowed} to the non-null destination in one export
     * cycle.
     * Returns the actual debit, zero for a non-positive limit or unavailable source. Never retains the destination.
     * An invalid receipt or inconsistent local debit is an illegal state.
     */
    int exportFluids(IFluidHandler target, Predicate<FluidStack> allowed, int limit);
}
