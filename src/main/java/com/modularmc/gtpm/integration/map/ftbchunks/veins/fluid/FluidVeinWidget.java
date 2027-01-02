package com.modularmc.gtpm.integration.map.ftbchunks.veins.fluid;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.client.gui.map.MapIconWidget;
import dev.ftb.mods.ftbchunks.client.gui.map.RegionMapPanel;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;

public class FluidVeinWidget extends MapIconWidget {

    public FluidVeinWidget(RegionMapPanel panel, FluidVeinIcon mapIcon) {
        super(panel, mapIcon);
    }

    @Override
    public FluidVeinIcon getMapIcon() {
        return (FluidVeinIcon) super.getMapIcon();
    }

    @Override
    public boolean isEnabled() {
        return getMapIcon().isEnabled();
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
        // The panel aligns both the hit box and texture to the chunk, independent of the waypoint's block.
        var icon = getMapIcon();
        if (!isEnabled()) return;
        boolean hovered = isMouseOver();
        icon.draw(MapType.LARGE_MAP, graphics, x, y, w, h, false, hovered ? 230 : 205);
        if (hovered) graphics.outline(x, y, w, h, icon.getColor());
    }
}
