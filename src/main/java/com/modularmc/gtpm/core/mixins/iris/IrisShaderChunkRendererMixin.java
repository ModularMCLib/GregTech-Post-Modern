package com.modularmc.gtpm.core.mixins.iris;

import com.modularmc.gtpm.client.bloom.BloomFrame;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 在 Iris 重定向后包装程序选择。仅发光副本绕过光影帧缓冲，绑定和清理仍由 Sodium 完成。 */
@NullMarked
@Mixin(value = ShaderChunkRenderer.class, remap = false)
public abstract class IrisShaderChunkRendererMixin {

    @Shadow
    protected abstract GlProgram<ChunkShaderInterface> compileProgram(ChunkShaderOptions options);

    @WrapOperation(method = "begin",
                   order = 11000,
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/ShaderChunkRenderer;compileProgram(Lnet/caffeinemc/mods/sodium/client/render/chunk/shader/ChunkShaderOptions;)Lnet/caffeinemc/mods/sodium/client/gl/shader/GlProgram;"))
    private GlProgram<ChunkShaderInterface> gtpm$emissionProgram(ShaderChunkRenderer renderer,
                                                                 ChunkShaderOptions options,
                                                                 Operation<GlProgram<ChunkShaderInterface>> original) {
        if (options.pass() == GTSodiumCompat.BLOOM_RENDER_PASS && BloomFrame.drawingOverlay()) {
            return compileProgram(options);
        }
        return original.call(renderer, options);
    }
}
