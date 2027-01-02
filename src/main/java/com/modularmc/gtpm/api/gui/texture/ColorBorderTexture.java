package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelperClient;

import java.awt.Color;

/**
 * Solid color border texture with the LDLib2 drawing contract exposed through the GTM texture facade.
 */
public class ColorBorderTexture extends TransformTexture {

    public int color;
    public int border;

    public ColorBorderTexture() {
        this(-2, 0x4f0ffddf);
    }

    public ColorBorderTexture(int border, int color) {
        this.color = color;
        this.border = border;
    }

    public ColorBorderTexture(int border, Color color) {
        this.color = color.getRGB();
        this.border = border;
    }

    public ColorBorderTexture setBorder(int border) {
        this.border = border;
        return this;
    }

    @Override
    public ColorBorderTexture setColor(int color) {
        this.color = color;
        return this;
    }

    @Override
    public ColorBorderTexture copy() {
        var copy = new ColorBorderTexture(border, color);
        copy.copyTransform(this);
        return copy;
    }

    @Override
    protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (border >= 0) {
            DrawerHelperClient.drawSolidRect(context, x - border, y + height, width + 2 * border, border, color);
            DrawerHelperClient.drawSolidRect(context, x - border, y, border, height, color);
            DrawerHelperClient.drawSolidRect(context, x + width, y, border, height, color);
            DrawerHelperClient.drawSolidRect(context, x - border, y - border, width + 2 * border, border, color);
            return;
        }
        float absBorder = Math.abs(border);
        DrawerHelperClient.drawSolidRect(context, x, y, width - absBorder, absBorder, color);
        DrawerHelperClient.drawSolidRect(context, x, y + absBorder, absBorder, height - absBorder, color);
        DrawerHelperClient.drawSolidRect(context, x + absBorder, y + height - absBorder, width - absBorder, absBorder,
                color);
        DrawerHelperClient.drawSolidRect(context, x + width - absBorder, y, absBorder, height - absBorder, color);
    }
}
