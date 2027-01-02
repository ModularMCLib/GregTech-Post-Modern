package com.modularmc.gtpm.client.renderer.normal;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;
import java.util.OptionalInt;

/** 渲染线程独占的图集与上传缓冲。各精灵共用同一块直接内存，逐级在原位缩小。 */
@NullMarked
public final class NormalTexture implements AutoCloseable {

    private final GpuTexture texture;
    private final GpuTextureView view;
    private final int specularX;
    private final int specularY;
    private @Nullable IntBuffer buffer;

    public NormalTexture(int width, int height, int levels) {
        // 沿短轴拼接法线与材质平面，未上传的精灵始终为零。
        specularX = width < height ? width : 0;
        specularY = width < height ? 0 : height;
        var device = RenderSystem.getDevice();
        texture = device.createTexture("gtpm:block_normals",
                GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width + specularX, height + specularY, 1, levels + 1);
        try {
            var encoder = device.createCommandEncoder();
            for (int level = 0; level <= levels; level++) {
                try (var mip = device.createTextureView(texture, level, 1)) {
                    encoder.createRenderPass(() -> "Clear GTPM surface atlas", mip, OptionalInt.of(0)).close();
                }
            }
            view = device.createTextureView(texture);
        } catch (RuntimeException | Error failure) {
            texture.close();
            throw failure;
        }
    }

    /** 仅 Sodium 的原生 OpenGL 地形程序需要纹理句柄。 */
    public int id() {
        return ((GlTexture) texture).glId();
    }

    public GpuTextureView view() {
        return view;
    }

    /** 逐帧只上传实际变化的精灵，法线与高光共用一次缩放缓冲。 */
    public void write(ObjectArrayList<NormalSprite> changes) {
        try {
            for (var sprite : changes) {
                int size = sprite.bufferPixels();
                if (buffer == null) buffer = MemoryUtil.memAllocInt(size);
                else if (buffer.capacity() < size) buffer = MemoryUtil.memRealloc(buffer, size);
                sprite.write(texture, buffer, specularX, specularY);
            }
        } finally {
            changes.clear();
        }
    }

    @Override
    public void close() {
        MemoryUtil.memFree(buffer);
        view.close();
        texture.close();
    }
}
