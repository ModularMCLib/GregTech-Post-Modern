package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.BlockSurface;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(value = BlockRenderer.class, remap = false)
public abstract class BlockRendererMixin {

    // 以降级后的实际层为准。仍需排序的面留在半透明缓冲，已降级的矿脉等交给不透明法线层。
    @WrapOperation(method = "bufferQuad",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;"))
    private ChunkModelBuilder gtpm$routeQuad(ChunkBuildBuffers buffers, TerrainRenderPass pass,
                                             Operation<ChunkModelBuilder> original,
                                             @Local(argsOnly = true) MutableQuadViewImpl quad,
                                             @Local @Nullable TextureAtlasSprite sprite,
                                             @Share("surface") LocalIntRef surface) {
        if (sprite != null && NormalAtlas.contains(sprite)) {
            var context = (AbstractBlockRenderContextAccessor) this;
            int tint = ((ModelQuadView) (Object) quad).sodium$getColorIndex();
            surface.set(BlockSurface.packed(context.gtpm$getState(), tint, sprite));
            if (pass == DefaultTerrainRenderPasses.SOLID || pass == DefaultTerrainRenderPasses.CUTOUT) {
                pass = GTSodiumCompat.NORMAL_RENDER_PASS;
            }
        }
        return original.call(buffers, pass);
    }

    // 只在最终写入时合并材质。低三位为 Sodium 的 mip 和裁剪参数，最高位留给透明面的归属标记。
    @WrapOperation(method = "bufferQuad",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V"))
    private void gtpm$writeSurface(ChunkMeshBufferBuilder buffer, ChunkVertexEncoder.Vertex[] vertices,
                                   int materialBits,
                                   Operation<Void> original, @Share("surface") LocalIntRef surface) {
        original.call(buffer, vertices, materialBits | surface.get() << 3);
    }
}
