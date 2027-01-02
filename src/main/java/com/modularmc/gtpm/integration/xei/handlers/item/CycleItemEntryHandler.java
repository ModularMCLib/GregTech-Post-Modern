package com.modularmc.gtpm.integration.xei.handlers.item;

import com.modularmc.gtpm.integration.xei.entry.item.ItemEntryList;
import com.modularmc.gtpm.integration.xei.entry.item.ItemStackList;
import com.modularmc.gtpm.integration.xei.handlers.CyclingResourceHandler;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class CycleItemEntryHandler extends CyclingResourceHandler<ItemStack, ItemResource> {

    private final List<ItemEntryList> entries;

    public CycleItemEntryHandler(List<ItemEntryList> entries) {
        super(entries.stream().map(entry -> entry == null ? List.<ItemStack>of() : entry.getStacks()).toList(), ItemStack.EMPTY);
        this.entries = entries;
    }

    public static CycleItemEntryHandler createFromStacks(List<List<ItemStack>> stacks) {
        return new CycleItemEntryHandler(stacks.stream().<ItemEntryList>map(ItemStackList::of).toList());
    }

    public @Nullable ItemEntryList getEntry(int index) {
        return entries.get(index);
    }

    @Override
    public ItemResource getResource(int index) {
        return ItemResource.of(current(index));
    }

    @Override
    public long getAmountAsLong(int index) {
        return current(index).getCount();
    }
}
