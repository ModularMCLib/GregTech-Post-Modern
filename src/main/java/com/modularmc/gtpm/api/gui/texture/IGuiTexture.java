package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

/**
 * GT textures use LDLib2's client renderer and normalized UV coordinates for partial progress fills.
 */
public interface IGuiTexture extends GTGuiTexture {

    EmptyTexture EMPTY = new EmptyTexture();

    @Override
    default IGuiTexture copy() {
        return this;
    }

    @Override
    default IGuiTexture setColor(int color) {
        return this;
    }

    @Override
    default IGuiTexture rotate(float degree) {
        return this;
    }

    @Override
    default IGuiTexture scale(float scale) {
        return this;
    }

    @Override
    default IGuiTexture transform(int xOffset, int yOffset) {
        return this;
    }

    default void updateTick() {}

    default void drawSubArea(GUIContext context, float x, float y, float width, float height, float drawnU,
                             float drawnV, float drawnWidth, float drawnHeight) {
        draw(context, x, y, width, height);
    }

    final class EmptyTexture implements IGuiTexture {

        @Override
        public IGuiTexture copy() {
            return this;
        }

        @Override
        public void draw(GUIContext context, float x, float y, float width, float height) {}
    }
}
