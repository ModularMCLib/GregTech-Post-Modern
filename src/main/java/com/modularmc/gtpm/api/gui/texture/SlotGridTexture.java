package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/** Draws one shared outline between adjacent 18-pixel slots without moving their item centers or hitboxes. */
public final class SlotGridTexture extends ResourceTexture {

    private static final int SIZE = 18;
    private static final float PIXEL = 1f / SIZE;

    public SlotGridTexture() {
        super(Sprite.SLOT);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void emitQuads(VertexConsumer buffer, Matrix4f matrix, int color, float x, float y,
                             float width, float height, float u, float v, float uw, float vh) {
        int rim = FastColor.ARGB32.multiply(color, MachineUIStyles.palette().slotBorderTint());
        super.emitQuads(buffer, matrix, rim, x, y, width, height, 0.5f, 1 - 0.5f * PIXEL, 0, 0);
        // The next cell owns each separator. Leave the far edge of the viewport visible even when scrolled.
        for (int top = 0; top < height; top += SIZE) {
            float h = Math.min(SIZE - 1, height - top - 2);
            for (int left = 0; left < width; left += SIZE) {
                float w = Math.min(SIZE - 1, width - left - 2);
                super.emitQuads(buffer, matrix, color, x + left + 1, y + top + 1, w, h,
                        PIXEL, PIXEL, 1 - 2 * PIXEL, 1 - 2 * PIXEL);
            }
        }
    }
}
