package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

/**
 * Draws multiple textures in declaration order.
 */
public class GuiTextureGroup extends TransformTexture {

    private IGuiTexture[] textures;

    public GuiTextureGroup(IGuiTexture... textures) {
        this.textures = textures;
    }

    public GuiTextureGroup setTextures(IGuiTexture... textures) {
        this.textures = textures;
        return this;
    }

    @Override
    public GuiTextureGroup copy() {
        var copy = new GuiTextureGroup(textures);
        copy.copyTransform(this);
        return copy;
    }

    @Override
    public GuiTextureGroup setColor(int color) {
        IGuiTexture[] copies = new IGuiTexture[textures.length];
        for (int i = 0; i < textures.length; i++) {
            copies[i] = textures[i].copy().setColor(color);
        }
        var copy = new GuiTextureGroup(copies);
        copy.copyTransform(this);
        return copy;
    }

    @Override
    public void updateTick() {
        for (IGuiTexture texture : textures) {
            texture.updateTick();
        }
    }

    @Override
    protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
        for (IGuiTexture texture : textures) {
            context.drawTexture(texture, x, y, width, height);
        }
    }
}
