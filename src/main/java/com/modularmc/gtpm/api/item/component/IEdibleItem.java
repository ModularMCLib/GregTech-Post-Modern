package com.modularmc.gtpm.api.item.component;

import net.minecraft.world.item.Item;

import org.jspecify.annotations.NullMarked;

/**
 * Installs a food's nutrition and use behavior while the item is being registered.
 * Attach the same component to show its consumption effects in the item tooltip.
 */
@NullMarked
public interface IEdibleItem extends IAddInformation {

    /** Configures the supplied properties before construction and returns them for chaining. */
    Item.Properties apply(Item.Properties properties);
}
