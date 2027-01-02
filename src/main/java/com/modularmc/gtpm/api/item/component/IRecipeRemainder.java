package com.modularmc.gtpm.api.item.component;

import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import org.jspecify.annotations.Nullable;

/** Computes the remainder for one crafting input without changing the live slot, including during preview. */
@FunctionalInterface
public interface IRecipeRemainder extends IItemComponent {

    /** Returns the single remaining container, or null when the recipe consumes it. */
    @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance input);

    /** Creates a detached, single-item copy of a crafting stack or recipe display template. */
    static ItemStack copyOne(ItemInstance input) {
        return input instanceof ItemStack stack ? stack.copyWithCount(1) : ((ItemStackTemplate) input).withCount(1).create();
    }
}
