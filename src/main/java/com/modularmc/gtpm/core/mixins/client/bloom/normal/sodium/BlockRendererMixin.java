package com.modularmc.gtpm.core.mixins.client.bloom.normal.sodium;

import com.modularmc.gtpm.client.util.TextureMetadataHelper;
import com.modularmc.gtpm.core.mixins.client.normal.sodium.AbstractBlockRenderContextAccessor;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockRenderer.class, remap = false)
public class BlockRendererMixin {

    @Shadow
    private ChunkBuildBuffers buffers;

    @Unique
    private ChunkVertexEncoder.Vertex[] gtpm$emission;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void gtpm$prepareEmission(CallbackInfo ci) {
        gtpm$emission = ChunkVertexEncoder.Vertex.uninitializedQuad();
    }

    @ModifyExpressionValue(method = "processQuad",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/fabricmc/fabric/api/renderer/v1/material/RenderMaterial;emissive()Z"))
    private boolean gtpm$rememberModelLight(boolean emissive, @Local(argsOnly = true) MutableQuadViewImpl quad) {
        // 在 shadeQuad 合并环境光和 bufferQuad 重排顶点前，通过 Sodium 的面接口读取模型光照。
        var model = (ModelQuadView) (Object) quad;
        for (int i = 0; i < 4; i++) {
            gtpm$emission[i].light = emissive ? LightTexture.FULL_BRIGHT : model.sodium$getLight(i);
        }
        return emissive;
    }

    @WrapOperation(method = "bufferQuad",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V"))
    private void gtceu$copyBloomQuad(ChunkMeshBufferBuilder instance, ChunkVertexEncoder.Vertex[] vertices, int bits,
                                     Operation<Void> original, @Local TextureAtlasSprite sprite,
                                     @Local ModelQuadFacing facing) {
        original.call(instance, vertices, bits);

        var context = (AbstractBlockRenderContextAccessor) this;
        if (sprite == null || !TextureMetadataHelper.hasBloom(sprite, context.gtpm$getState(),
                context.gtpm$getQuadLightData().lm, gtpm$emission[0].light, gtpm$emission[1].light,
                gtpm$emission[2].light, gtpm$emission[3].light))
            return;

        ChunkModelBuilder bloomBuilder = this.buffers.get(GTSodiumCompat.BLOOM_RENDER_PASS);
        ChunkMeshBufferBuilder vertexBuffer = bloomBuilder.getVertexBuffer(facing);

        // 只修改本线程复用的发光副本。原始面的染色、光照和环境遮蔽保持不变。
        for (int i = 0; i < 4; i++) {
            var copy = gtpm$emission[i];
            ChunkVertexEncoder.Vertex.copyVertexTo(vertices[i], copy);
            copy.light = LightTexture.FULL_BRIGHT;
            copy.ao = 1;
        }
        vertexBuffer.push(gtpm$emission, bits);
        bloomBuilder.addSprite(sprite);
    }
}
