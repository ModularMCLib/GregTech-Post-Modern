package com.modularmc.gtpm.client.renderer.item.decorator;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.LampBlockItem;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

import org.jetbrains.annotations.NotNull;

public class GTLampItemOverlayRenderer implements IItemDecorator {

    public static final GTLampItemOverlayRenderer INSTANCE = new GTLampItemOverlayRenderer();

    private GTLampItemOverlayRenderer() {}

    @Override
    public boolean render(@NotNull GuiGraphicsExtractor graphics, @NotNull Font font,
                          ItemStack stack, int xPosition, int yPosition) {
        LampBlockItem.LampData lampData = stack.get(GTDataComponents.LAMP_DATA);
        if (lampData == null) {
            return false;
        }
        if (lampData.lit() && lampData.bloom()) {
            return false;
        }

        var context = GUIContext.of(graphics, 0, 0, 0);
        if (!lampData.bloom()) {
            context.drawTexture(GuiTextures.LAMP_NO_BLOOM, xPosition, yPosition, 16, 16);
        }
        if (!lampData.lit()) {
            context.drawTexture(GuiTextures.LAMP_NO_LIGHT, xPosition, yPosition, 16, 16);
        }
        return true;
    }
}
