package com.modularmc.gtpm.api.item.component;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.NotNull;

/**
 * Provides a drawable HUD for the item
 */
public interface IItemHUDProvider extends IItemComponent {

    /**
     * @return if the HUD needs to be drawn
     */
    default boolean shouldDrawHUD() {
        return true;
    }

    /**
     * Draws the HUD
     *
     * @param stack the ItemStack to retrieve information from
     */
    default void drawHUD(ItemStack stack, GuiGraphicsExtractor guiGraphics) {}

    /**
     * Checks and draws the hud for a provider
     *
     * @param provider the provider whose hud to draw
     * @param stack    the stack the provider should use
     */
    static void tryDrawHud(@NotNull IItemHUDProvider provider, @NotNull ItemStack stack, GuiGraphicsExtractor guiGraphics) {
        if (provider.shouldDrawHUD()) provider.drawHUD(stack, guiGraphics);
    }
}
