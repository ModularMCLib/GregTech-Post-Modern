package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

/**
 * Pixel-oriented transform base used by GTM textures during the LDLib2 UI migration.
 */
public abstract class TransformTexture implements IGuiTexture {

    protected float xOffset;
    protected float yOffset;
    protected float scale = 1;
    protected float rotation;

    @Override
    public TransformTexture rotate(float degree) {
        rotation = degree;
        return this;
    }

    @Override
    public TransformTexture scale(float scale) {
        this.scale = scale;
        return this;
    }

    public TransformTexture transform(float xOffset, float yOffset) {
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        return this;
    }

    @Override
    public TransformTexture transform(int xOffset, int yOffset) {
        return transform((float) xOffset, (float) yOffset);
    }

    protected void copyTransform(TransformTexture texture) {
        this.xOffset = texture.xOffset;
        this.yOffset = texture.yOffset;
        this.scale = texture.scale;
        this.rotation = texture.rotation;
    }

    protected void preDraw(GUIContext context, float x, float y, float width, float height) {
        context.pose.pushPose();
        context.currentPose().translate(xOffset + x + width / 2f, yOffset + y + height / 2f)
                .scale(scale, scale)
                .rotate((float) Math.toRadians(rotation))
                .translate(-x - width / 2f, -y - height / 2f);
        context.refreshLocalMouse();
    }

    protected void postDraw(GUIContext context) {
        context.pose.popPose();
    }

    @Override
    public final void draw(GUIContext context, float x, float y, float width, float height) {
        if (scale == 1 && rotation == 0 && xOffset == 0 && yOffset == 0) {
            drawInternal(context, x, y, width, height);
            return;
        }
        preDraw(context, x, y, width, height);
        try {
            drawInternal(context, x, y, width, height);
        } finally {
            postDraw(context);
        }
    }

    @Override
    public final void drawSubArea(GUIContext context, float x, float y, float width, float height, float drawnU,
                                  float drawnV, float drawnWidth, float drawnHeight) {
        if (scale == 1 && rotation == 0 && xOffset == 0 && yOffset == 0) {
            drawSubAreaInternal(context, x, y, width, height, drawnU, drawnV, drawnWidth, drawnHeight);
            return;
        }
        preDraw(context, x, y, width, height);
        try {
            drawSubAreaInternal(context, x, y, width, height, drawnU, drawnV, drawnWidth, drawnHeight);
        } finally {
            postDraw(context);
        }
    }

    protected abstract void drawInternal(GUIContext context, float x, float y, float width, float height);

    protected void drawSubAreaInternal(GUIContext context, float x, float y, float width, float height, float drawnU,
                                       float drawnV, float drawnWidth, float drawnHeight) {
        drawInternal(context, x, y, width, height);
    }
}
