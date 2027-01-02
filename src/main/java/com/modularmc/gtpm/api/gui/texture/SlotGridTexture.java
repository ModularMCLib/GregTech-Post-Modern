package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.resources.Identifier;

/** Tiles complete slot sprites so each item has a 16-pixel face and its own one-pixel bevel. */
public final class SlotGridTexture extends ResourceTexture {

    private static final int SIZE = 18;

    public SlotGridTexture() {
        super(Sprite.SLOT);
    }

    @Override
    protected void emitQuads(GUIContext context, Identifier location, int color, float x, float y,
                             float width, float height, float u, float v, float uw, float vh) {
        for (int top = 0; top < height; top += SIZE) {
            float h = Math.min(SIZE, height - top);
            for (int left = 0; left < width; left += SIZE) {
                float w = Math.min(SIZE, width - left);
                super.emitQuads(context, location, color, x + left, y + top, w, h, 0, 0, w / SIZE, h / SIZE);
            }
        }
    }
}
