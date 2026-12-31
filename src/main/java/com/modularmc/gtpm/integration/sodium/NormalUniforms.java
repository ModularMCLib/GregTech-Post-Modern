package com.modularmc.gtpm.integration.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalLighting;

import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import static org.lwjgl.opengl.GL20C.*;

/** 每个地形程序单独缓存采样器和光照参数，随渲染器一起释放。 */
@NullMarked
public final class NormalUniforms {

    private @Nullable GlProgram<ChunkShaderInterface> bound;
    private int sunLocation;

    public void apply(GlProgram<ChunkShaderInterface> activeProgram) {
        // 程序重建后驱动可能复用数值句柄，因此按 GlProgram 实例更新缓存。
        if (bound != activeProgram) {
            int program = activeProgram.handle();
            glUniform1i(glGetUniformLocation(program, "NormalAtlas"), NormalLighting.SAMPLER);
            sunLocation = glGetUniformLocation(program, "SunAndStrength");
            bound = activeProgram;
        }
        var light = NormalLighting.sun();
        glUniform4f(sunLocation, light.x(), light.y(), light.z(), light.w());
    }
}
