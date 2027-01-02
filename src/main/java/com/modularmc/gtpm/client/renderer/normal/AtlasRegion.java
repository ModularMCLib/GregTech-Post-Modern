package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

/** 记录拼接时的像素矩形。与原版动画着色器一样，边距使用最近的边缘像素填充。 */
@NullMarked
public record AtlasRegion(int x, int y, int width, int height, int padding) {

    public static AtlasRegion of(TextureAtlasSprite sprite, int atlasWidth) {
        int border = Math.round(sprite.getU0() * atlasWidth) - sprite.getX();
        return new AtlasRegion(sprite.getX(), sprite.getY(), sprite.contents().width(), sprite.contents().height(), border);
    }

    public int uploadPixels() {
        return (width + 2 * padding) * (height + 2 * padding);
    }

    /** 渲染线程使用，source 和 scratch 各自从零起算。offset 指向同一图集内目标材质平面的原点。 */
    public void upload(GpuTexture texture, int level, IntBuffer source, int stride, IntBuffer scratch,
                       int offsetX, int offsetY) {
        int w = width >> level, h = height >> level, edge = padding >> level;
        int row = w + 2 * edge;
        for (int v = 0; v < h; v++) {
            int in = v * stride;
            int out = (v + edge) * row;
            scratch.put(out + edge, source, in, w);
            int left = source.get(in), right = source.get(in + w - 1);
            for (int i = 0; i < edge; i++) {
                scratch.put(out + i, left);
                scratch.put(out + edge + w + i, right);
            }
        }
        for (int i = 0; i < edge; i++) {
            scratch.put(i * row, scratch, edge * row, row);
            scratch.put((edge + h + i) * row, scratch, (edge + h - 1) * row, row);
        }
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, MemoryUtil.memByteBuffer(scratch),
                NativeImage.Format.RGBA, level, 0, (x + offsetX) >> level, (y + offsetY) >> level, row, h + 2 * edge);
    }
}
