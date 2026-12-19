package com.modularmc.gtpm.api.transfer.item;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import org.jspecify.annotations.NullMarked;

import java.util.function.Predicate;

/**
 * A machine output that controls its own slots, or delegates to their actual owner.
 * Only the level thread may initiate a transfer. Rejected contents stay at the source, even on output-only sides.
 */
@NullMarked
public interface ItemExportSource extends IItemHandler {

    /**
     * Offers at most {@code limit} items passing {@code allowed} to the non-null destination in one export cycle.
     * Returns the actual debit, zero for a non-positive limit or unavailable source. Never retains the destination.
     * An invalid receipt or inconsistent local debit is an illegal state.
     */
    int exportItems(IItemHandler target, Predicate<ItemStack> allowed, int limit);
}
