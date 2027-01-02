package com.modularmc.gtpm.client.renderer.normal;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL13C.*;
import static org.lwjgl.opengl.GL44C.glClearTexImage;

/** 渲染线程独占的图集与上传缓冲。各精灵共用同一块直接内存，逐级在原位缩小。 */
@NullMarked
public final class NormalTexture implements AutoCloseable {

    private final int id;
    private final int levels;
    private final int specularX;
    private final int specularY;
    private IntBuffer buffer;

    public NormalTexture(int width, int height, int levels) {
        this.levels = levels;
        // 沿短轴拼接法线与材质平面，未上传的精灵始终为零。
        specularX = width < height ? width : 0;
        specularY = width < height ? 0 : height;
        id = TextureUtil.generateTextureId();
        try {
            buffer = MemoryUtil.memAllocInt(256);
            try {
                upload(id, () -> initialize(width + specularX, height + specularY));
            } catch (RuntimeException | Error failure) {
                MemoryUtil.memFree(buffer);
                throw failure;
            }
        } catch (RuntimeException | Error failure) {
            TextureUtil.releaseTextureId(id);
            throw failure;
        }
    }

    public int id() {
        return id;
    }

    private void initialize(int width, int height) {
        TextureUtil.prepareImage(id, levels, width, height);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, levels > 0 ? GL_NEAREST_MIPMAP_LINEAR : GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        var caps = GL.getCapabilities();
        boolean clear = caps.OpenGL44 || caps.GL_ARB_clear_texture;
        int count = clear ? 1 : width * Math.min(32, height);
        reserve(count);
        for (int i = 0; i < count; i++) buffer.put(i, 0);
        for (int level = 0; level <= levels; level++) {
            if (glGetTexLevelParameteri(GL_TEXTURE_2D, level, GL_TEXTURE_WIDTH) != width >> level) {
                throw new IllegalStateException("Could not allocate normal atlas mip level " + level);
            }
            if (clear) {
                glClearTexImage(id, level, GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
            } else {
                int h = height >> level;
                for (int y = 0; y < h; y += 32) {
                    glTexSubImage2D(GL_TEXTURE_2D, level, 0, y, width >> level, Math.min(32, h - y),
                            GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
                }
            }
        }
    }

    private void reserve(int pixels) {
        if (buffer.capacity() < pixels) buffer = MemoryUtil.memRealloc(buffer, pixels);
    }

    /** 只有实际发生变化的批次才保存一次像素解包状态，绝不为单张精灵查询绑定。 */
    public void write(ObjectArrayList<NormalSprite> changes) {
        if (changes.isEmpty()) return;
        try {
            upload(id, () -> {
                for (int i = 0; i < changes.size(); i++) {
                    var sprite = changes.get(i);
                    reserve(sprite.pixelCount());
                    sprite.write(buffer, levels, specularX, specularY);
                }
            });
        } finally {
            changes.clear();
        }
    }

    /** 在渲染线程批量更新指定图集，离开时恢复调用方的绑定与像素解包状态。 */
    public static void upload(int id, Runnable write) {
        int unit = GlStateManager._getActiveTexture() - GL_TEXTURE0;
        int bound = Math.max(0, GlStateManager.TEXTURES[unit].binding);
        int row = glGetInteger(GL_UNPACK_ROW_LENGTH);
        int x = glGetInteger(GL_UNPACK_SKIP_PIXELS);
        int y = glGetInteger(GL_UNPACK_SKIP_ROWS);
        int alignment = glGetInteger(GL_UNPACK_ALIGNMENT);
        try {
            GlStateManager._bindTexture(id);
            glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            write.run();
        } finally {
            glPixelStorei(GL_UNPACK_ROW_LENGTH, row);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, x);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, y);
            glPixelStorei(GL_UNPACK_ALIGNMENT, alignment);
            GlStateManager._bindTexture(bound);
        }
    }

    @Override
    public void close() {
        MemoryUtil.memFree(buffer);
        TextureUtil.releaseTextureId(id);
    }
}
