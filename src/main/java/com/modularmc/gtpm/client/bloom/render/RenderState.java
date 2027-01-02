package com.modularmc.gtpm.client.bloom.render;

import static org.lwjgl.opengl.GL33C.*;

/** 只包围自有 RGBA16F 后处理，退出时原样归还 OpenGL 状态，不改变原版设备的状态缓存。 */
public final class RenderState implements AutoCloseable {

    private final int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
    private final int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
    private final int program = glGetInteger(GL_CURRENT_PROGRAM);
    private final int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int texture = glGetInteger(GL_ACTIVE_TEXTURE);
    private final int[] bindings = new int[3];
    private final int[] samplers = new int[3];
    private final int[] viewport = new int[4];
    private final int[] color = new int[4];
    private final boolean depth = glIsEnabled(GL_DEPTH_TEST);
    private final boolean writeDepth = glGetBoolean(GL_DEPTH_WRITEMASK);
    private final boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
    private final boolean cull = glIsEnabled(GL_CULL_FACE);
    private final boolean blend = glIsEnabled(GL_BLEND);

    public RenderState() {
        glGetIntegerv(GL_VIEWPORT, viewport);
        glGetIntegerv(GL_COLOR_WRITEMASK, color);
        for (int i = 0; i < bindings.length; ++i) {
            glActiveTexture(GL_TEXTURE0 + i);
            bindings[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
            samplers[i] = glGetInteger(GL_SAMPLER_BINDING);
            glBindSampler(i, 0);
        }
        glActiveTexture(texture);
    }

    /** 合成直接挂接主视图纹理，默认窗口的多重采样与它无关。 */
    public boolean fullViewport(int width, int height) {
        return viewport[0] == 0 && viewport[1] == 0 &&
                viewport[2] == width && viewport[3] == height && !scissor;
    }

    @Override
    public void close() {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        glColorMask(color[0] != 0, color[1] != 0, color[2] != 0, color[3] != 0);
        glDepthMask(writeDepth);
        if (depth) glEnable(GL_DEPTH_TEST);
        else glDisable(GL_DEPTH_TEST);
        if (cull) glEnable(GL_CULL_FACE);
        else glDisable(GL_CULL_FACE);
        if (blend) glEnable(GL_BLEND);
        else glDisable(GL_BLEND);
        for (int i = 0; i < bindings.length; ++i) {
            glActiveTexture(GL_TEXTURE0 + i);
            glBindTexture(GL_TEXTURE_2D, bindings[i]);
            glBindSampler(i, samplers[i]);
        }
        glActiveTexture(texture);
        glUseProgram(program);
        glBindVertexArray(vao);
    }
}
