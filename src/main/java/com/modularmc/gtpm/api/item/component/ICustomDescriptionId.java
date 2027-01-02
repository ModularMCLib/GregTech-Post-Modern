package com.modularmc.gtpm.api.item.component;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

public interface ICustomDescriptionId extends IItemComponent {

    /** Returns a stack-specific display name, or null to retain the item name component. */
    @Nullable Component getItemName(ItemStack stack);
}
