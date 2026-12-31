package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;
import com.modularmc.gtpm.integration.sodium.NormalRegion;
import com.modularmc.gtpm.integration.sodium.NormalUniforms;

import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.device.RenderDevice;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkFogMode;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.GlStateManager;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class DefaultChunkRendererMixin extends ShaderChunkRenderer {

    @Unique
    private final NormalUniforms gtpm$transparentUniforms = new NormalUniforms();
    @Unique
    private @Nullable ChunkShaderOptions gtpm$transparentOptions;

    protected DefaultChunkRendererMixin(RenderDevice device, ChunkVertexType vertexType) {
        super(device, vertexType);
    }

    @Shadow
    private static void setModelMatrixUniforms(ChunkShaderInterface shader, RenderRegion region,
                                               CameraTransform camera) {
        throw new AssertionError();
    }

    // 不拆分或重排批次。仅含目标面的区域临时切换程序，混合区域再按面上的材质位筛选。
    @WrapOperation(method = "render",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/gl/tessellation/GlTessellation;Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;)V"))
    private void gtpm$drawTranslucent(CommandList commands, GlTessellation tessellation, MultiDrawBatch batch,
                                      Operation<Void> original, @Local(argsOnly = true) TerrainRenderPass pass,
                                      @Local(argsOnly = true) ChunkRenderMatrices matrices,
                                      @Local(argsOnly = true) CameraTransform camera, @Local RenderRegion region) {
        if (pass != DefaultTerrainRenderPasses.TRANSLUCENT || !((NormalRegion) region).gtpm$hasNormalSections() ||
                NormalAtlas.texture() == 0 || !NormalAtlas.drawLayers()) {
            original.call(commands, tessellation, batch);
            return;
        }

        if (gtpm$transparentOptions == null) {
            gtpm$transparentOptions = new ChunkShaderOptions(ChunkFogMode.SMOOTH, GTSodiumCompat.NORMAL_TRANSLUCENT,
                    vertexType);
        }
        var program = compileProgram(gtpm$transparentOptions);
        var uniforms = program.getInterface();
        int unit = GlStateManager._getActiveTexture();
        int previous = NormalLighting.binding();
        try {
            program.bind();
            uniforms.setupState();
            uniforms.setProjectionMatrix(matrices.projection());
            uniforms.setModelViewMatrix(matrices.modelView());
            setModelMatrixUniforms(uniforms, region, camera);
            gtpm$transparentUniforms.apply(program);
            NormalLighting.bind(NormalAtlas.texture(), unit);
            original.call(commands, tessellation, batch);
        } finally {
            uniforms.resetState();
            activeProgram.bind();
            NormalLighting.bind(previous, unit);
        }
    }
}
