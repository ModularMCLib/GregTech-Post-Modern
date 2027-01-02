package com.modularmc.gtpm.api.multiblock.autobuild;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** An immutable item and its full set of components, independent of stack size. */
public record MaterialKey(ItemResource resource) {

    public MaterialKey {
        if (resource.isEmpty()) {
            throw new IllegalArgumentException("An automatic-build material key cannot be empty");
        }
    }

    public static MaterialKey of(ItemStack stack) {
        return new MaterialKey(ItemResource.of(stack));
    }

    /** Returns a new single-item stack for placement or display. */
    public ItemStack prototype() {
        return resource.toStack();
    }

    public boolean matches(ItemStack stack) {
        return resource.matches(stack);
    }
}
