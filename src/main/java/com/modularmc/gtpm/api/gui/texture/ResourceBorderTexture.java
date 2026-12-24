package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.UITemplate.Size;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Nine-sliced resource texture used by GTM GUI backgrounds and slots.
 */
public class ResourceBorderTexture extends ResourceTexture {

    public static final ResourceBorderTexture BORDERED_BACKGROUND = new ResourceBorderTexture(
            "gtpm:textures/gui/base/background.png", 16, 16, 4, 4);

    public Size borderSize;
    public Size imageSize;

    public ResourceBorderTexture() {
        this("gtpm:textures/gui/base/background.png", 16, 16, 4, 4);
    }

    public ResourceBorderTexture(Sprite sprite, int size, int border) {
        super(sprite);
        borderSize = new Size(border, border);
        imageSize = new Size(size, size);
    }

    /** Keep the original resource ID in serialized recipe XML while resolving the artwork at draw time. */
    public ResourceBorderTexture(Sprite sprite, String legacyId, int size, int border) {
        this(sprite, size, border);
        imageLocation = ResourceLocation.parse(legacyId);
    }

    public ResourceBorderTexture(String imageLocation, int imageWidth, int imageHeight, int cornerWidth,
                                 int cornerHeight) {
        super(imageLocation);
        borderSize = new Size(cornerWidth, cornerHeight);
        imageSize = new Size(imageWidth, imageHeight);
    }

    public ResourceBorderTexture setBorderSize(int width, int height) {
        borderSize = new Size(width, height);
        return this;
    }

    public ResourceBorderTexture setImageSize(int width, int height) {
        imageSize = new Size(width, height);
        return this;
    }

    @Override
    public ResourceBorderTexture copy() {
        var copy = new ResourceBorderTexture(imageLocation.toString(), imageSize.width(), imageSize.height(),
                borderSize.width(), borderSize.height());
        copyStyleTo(copy);
        return copy;
    }

    @Override
    public ResourceBorderTexture setColor(int color) {
        super.setColor(color);
        return this;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void emitQuads(VertexConsumer buffer, Matrix4f matrix, int drawColor, float x, float y,
                             float width, float height, float drawnU, float drawnV, float drawnWidth,
                             float drawnHeight) {
        int borderWidth = borderSize.width();
        int borderHeight = borderSize.height();
        // Native-size slots need just one quad. Tiny controls cannot fit two full borders.
        if ((width == imageSize.width() && height == imageSize.height()) ||
                width < 2 * borderWidth || height < 2 * borderHeight) {
            super.emitQuads(buffer, matrix, drawColor, x, y, width, height, 0, 0, 1, 1);
            return;
        }
        float cornerWidth = (float) borderWidth / imageSize.width();
        float cornerHeight = (float) borderHeight / imageSize.height();

        super.emitQuads(buffer, matrix, drawColor, x, y, borderWidth, borderHeight, 0, 0, cornerWidth, cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x + width - borderWidth, y, borderWidth, borderHeight,
                1 - cornerWidth, 0, cornerWidth, cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x, y + height - borderHeight, borderWidth, borderHeight,
                0, 1 - cornerHeight, cornerWidth, cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x + width - borderWidth, y + height - borderHeight,
                borderWidth, borderHeight, 1 - cornerWidth, 1 - cornerHeight, cornerWidth, cornerHeight);

        super.emitQuads(buffer, matrix, drawColor, x + borderWidth, y, width - 2 * borderWidth, borderHeight,
                cornerWidth, 0, 1 - 2 * cornerWidth, cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x + borderWidth, y + height - borderHeight,
                width - 2 * borderWidth, borderHeight, cornerWidth, 1 - cornerHeight,
                1 - 2 * cornerWidth, cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x, y + borderHeight, borderWidth, height - 2 * borderHeight,
                0, cornerHeight, cornerWidth, 1 - 2 * cornerHeight);
        super.emitQuads(buffer, matrix, drawColor, x + width - borderWidth, y + borderHeight, borderWidth,
                height - 2 * borderHeight, 1 - cornerWidth, cornerHeight, cornerWidth, 1 - 2 * cornerHeight);

        super.emitQuads(buffer, matrix, drawColor, x + borderWidth, y + borderHeight,
                width - 2 * borderWidth, height - 2 * borderHeight, cornerWidth, cornerHeight,
                1 - 2 * cornerWidth, 1 - 2 * cornerHeight);
    }
}
