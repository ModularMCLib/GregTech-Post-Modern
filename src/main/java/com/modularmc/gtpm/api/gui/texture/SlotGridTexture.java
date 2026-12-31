package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/** Tiles complete slot sprites so each item has a 16-pixel face and its own one-pixel bevel. */
public final class SlotGridTexture extends ResourceTexture {

    private static final int SIZE = 18;

    public SlotGridTexture() {
        super(Sprite.SLOT);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void emitQuads(VertexConsumer buffer, Matrix4f matrix, int color, float x, float y,
                             float width, float height, float u, float v, float uw, float vh) {
        for (int top = 0; top < height; top += SIZE) {
            float h = Math.min(SIZE, height - top);
            for (int left = 0; left < width; left += SIZE) {
                float w = Math.min(SIZE, width - left);
                super.emitQuads(buffer, matrix, color, x + left, y + top, w, h, 0, 0, w / SIZE, h / SIZE);
            }
        }
    }
}
