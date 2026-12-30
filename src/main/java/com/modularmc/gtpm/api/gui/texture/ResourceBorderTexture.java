package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.UITemplate.Size;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Nine-sliced resource texture used by GTM GUI backgrounds and slots.
 */
public class ResourceBorderTexture extends ResourceTexture {

    public static final ResourceBorderTexture BORDERED_BACKGROUND = new ResourceBorderTexture();

    public Size borderSize;
    public Size imageSize;

    public ResourceBorderTexture() {
        this(Sprite.BACKGROUND, 16, 4);
    }

    public ResourceBorderTexture(Sprite sprite, int size, int border) {
        super(sprite);
        borderSize = new Size(border, border);
        imageSize = new Size(size, size);
    }

    /** Keep a legacy resource ID for callers that inspect imageLocation while drawing the active sprite. */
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
        if (width < 2 || height < 2) {
            super.emitQuads(buffer, matrix, drawColor, x, y, width, height, 0, 0, 1, 1);
            return;
        }
        var role = sprite();
        if ((role == Sprite.BACKGROUND || role == Sprite.TITLE) && width >= 4 && height >= 4) {
            // The title overlaps the top rim by two pixels. Continue its sides into the window with no divider.
            boolean title = role == Sprite.TITLE;
            int rim = FastColor.ARGB32.multiply(drawColor, MachineUIStyles.palette().frameTint());
            float pixel = 1f / imageSize.height();
            super.emitQuads(buffer, matrix, drawColor, x, y, width, title ? height - 1 : height,
                    0.5f, 0.5f * pixel, 0, 0);
            super.emitQuads(buffer, matrix, rim, x + 1, y + 1, width - 2, title ? height - 1 : height - 2,
                    1.5f / imageSize.width(), 0.5f, 0, 0);
            super.emitQuads(buffer, matrix, drawColor, x + 2, y + 2, width - 4, title ? height - 2 : height - 4,
                    2f / imageSize.width(), 2 * pixel, 1 - 4f / imageSize.width(), 1 - 5 * pixel);
            return;
        }
        if (role == Sprite.INSET || role == Sprite.SLOT || role == Sprite.FLUID_SLOT || role == Sprite.SLOT_DARK) {
            float u = 1f / imageSize.width();
            float v = 1f / imageSize.height();
            var palette = MachineUIStyles.palette();
            int rim = FastColor.ARGB32.multiply(drawColor,
                    role == Sprite.INSET ? palette.frameTint() : palette.slotBorderTint());
            super.emitQuads(buffer, matrix, rim, x, y, width, height, 0.5f, 1 - 0.5f * v, 0, 0);
            super.emitQuads(buffer, matrix, drawColor, x + 1, y + 1, width - 2, height - 2,
                    u, v, 1 - 2 * u, 1 - 2 * v);
            return;
        }
        if (role == Sprite.SCREEN_FRAME) {
            // Fill transparent corner texels behind the screen's own decorative border.
            super.emitQuads(buffer, matrix, drawColor, x, y, width, 1, 0.5f, 0, 0, 0);
            super.emitQuads(buffer, matrix, drawColor, x, y + height - 1, width, 1, 0.5f, 0, 0, 0);
        }
        if (width == imageSize.width() && height == imageSize.height()) {
            super.emitQuads(buffer, matrix, drawColor, x, y, width, height, 0, 0, 1, 1);
            return;
        }
        // Keep the outer pixels at 1:1 on narrow controls without shrinking the other axis.
        int borderWidth = Math.min(borderSize.width(), (int) width / 2);
        int borderHeight = Math.min(borderSize.height(), (int) height / 2);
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
