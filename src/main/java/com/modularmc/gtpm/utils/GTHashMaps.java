package com.modularmc.gtpm.utils;

import com.google.common.math.LongMath;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

import it.unimi.dsi.fastutil.objects.*;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GTHashMaps {

    private GTHashMaps() {}

    /** Resource identity includes components. The count is held outside the stack to avoid truncation. */
    public static <R extends Resource> Object2LongMap<R> fromHandler(ResourceHandler<R> handler, boolean linked) {
        Object2LongMap<R> totals = linked ? new Object2LongLinkedOpenHashMap<>() : new Object2LongOpenHashMap<>();
        for (int slot = 0; slot < handler.size(); slot++) {
            var resource = handler.getResource(slot);
            if (!resource.isEmpty()) totals.mergeLong(resource, handler.getAmountAsLong(slot), LongMath::saturatedAdd);
        }
        return totals;
    }

    public static Object2LongMap<ItemResource> fromItemStackCollection(Iterable<ItemStack> items, boolean linked) {
        Object2LongMap<ItemResource> totals = linked ? new Object2LongLinkedOpenHashMap<>() : new Object2LongOpenHashMap<>();
        for (var stack : items) {
            if (!stack.isEmpty()) totals.mergeLong(ItemResource.of(stack), stack.getCount(), LongMath::saturatedAdd);
        }
        return totals;
    }

    public static Object2LongMap<FluidResource> fromFluidCollection(Iterable<FluidStack> fluids) {
        var totals = new Object2LongLinkedOpenHashMap<FluidResource>();
        for (var stack : fluids) {
            if (!stack.isEmpty()) totals.mergeLong(FluidResource.of(stack), stack.getAmount(), LongMath::saturatedAdd);
        }
        return totals;
    }
}
