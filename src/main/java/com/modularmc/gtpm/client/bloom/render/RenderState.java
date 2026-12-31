package com.modularmc.gtpm.client.bloom.render;

import net.minecraft.client.renderer.ShaderInstance;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import org.jspecify.annotations.Nullable;

import static org.lwjgl.opengl.GL30C.*;

/** 仅在渲染线程使用。退出时分别恢复调用方原有的读、写帧缓冲及绘制状态。 */
public final class RenderState implements AutoCloseable {

    private final int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
    private final int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
    private final int program = glGetInteger(GL_CURRENT_PROGRAM);
    private final int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int texture = glGetInteger(GL_ACTIVE_TEXTURE);
    private final int[] bindings = new int[3];
    private final int[] viewport = new int[4];
    private final int[] color = new int[4];
    private final boolean depth = glIsEnabled(GL_DEPTH_TEST);
    private final boolean writeDepth = glGetBoolean(GL_DEPTH_WRITEMASK);
    private final int depthFunc = glGetInteger(GL_DEPTH_FUNC);
    private final boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
    private final boolean cull = glIsEnabled(GL_CULL_FACE);
    private final boolean blend = glIsEnabled(GL_BLEND);
    private final int src = glGetInteger(GL_BLEND_SRC_RGB);
    private final int dst = glGetInteger(GL_BLEND_DST_RGB);
    private final int srcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
    private final int dstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
    private final boolean offset = glIsEnabled(GL_POLYGON_OFFSET_FILL);
    private final float factor = glGetFloat(GL_POLYGON_OFFSET_FACTOR);
    private final float units = glGetFloat(GL_POLYGON_OFFSET_UNITS);
    private final @Nullable ShaderInstance shader = RenderSystem.getShader();
    private final int atlas = RenderSystem.getShaderTexture(0);
    private final int lightmap = RenderSystem.getShaderTexture(2);

    public RenderState() {
        glGetIntegerv(GL_VIEWPORT, viewport);
        glGetIntegerv(GL_COLOR_WRITEMASK, color);
        for (int i = 0; i < bindings.length; ++i) {
            RenderSystem.activeTexture(GL_TEXTURE0 + i);
            bindings[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
        }
        RenderSystem.activeTexture(texture);
    }

    public boolean fullViewport(int framebuffer, int width, int height) {
        return draw == framebuffer && fullViewport(width, height);
    }

    public boolean fullViewport(int width, int height) {
        return viewport[0] == 0 && viewport[1] == 0 &&
                viewport[2] == width && viewport[3] == height && !scissor && glGetInteger(GL_SAMPLES) == 0;
    }

    @Override
    public void close() {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        RenderSystem.colorMask(color[0] != 0, color[1] != 0, color[2] != 0, color[3] != 0);
        RenderSystem.depthMask(writeDepth);
        RenderSystem.depthFunc(depthFunc);
        if (depth) RenderSystem.enableDepthTest();
        else RenderSystem.disableDepthTest();
        if (cull) RenderSystem.enableCull();
        else RenderSystem.disableCull();
        RenderSystem.polygonOffset(factor, units);
        if (offset) RenderSystem.enablePolygonOffset();
        else RenderSystem.disablePolygonOffset();
        RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        if (blend) RenderSystem.enableBlend();
        else RenderSystem.disableBlend();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, atlas);
        RenderSystem.setShaderTexture(2, lightmap);
        for (int i = 0; i < bindings.length; ++i) {
            RenderSystem.activeTexture(GL_TEXTURE0 + i);
            RenderSystem.bindTexture(bindings[i]);
        }
        RenderSystem.activeTexture(texture);
        glUseProgram(program);
        BufferUploader.invalidate();
        glBindVertexArray(vao);
    }
}
