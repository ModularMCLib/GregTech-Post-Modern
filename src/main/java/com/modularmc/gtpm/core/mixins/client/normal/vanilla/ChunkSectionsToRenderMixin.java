package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.bloom.BloomFrame;
import com.modularmc.gtpm.client.bloom.render.BloomPipeline;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;

import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 同一组可见区段供普通着色和发光采集使用，保留原版半透明索引顺序。 */
@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsToRenderMixin {

    @Inject(method = "renderGroup", at = @At("HEAD"))
    private void gtpm$rememberTerrain(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci,
                                      @Share("light") LocalRef<GpuBufferSlice> light) {
        light.set(NormalLighting.prepareLight());
        if (group == ChunkSectionLayerGroup.OPAQUE) {
            var sections = (ChunkSectionsToRender) (Object) this;
            BloomFrame.captureTerrain(() -> BloomPipeline.drawTerrain(sections, sampler));
        }
    }

    @ModifyArg(method = "renderGroup", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private RenderPipeline gtpm$terrainPipeline(RenderPipeline pipeline, @Local RenderPass pass,
                                                @Share("light") LocalRef<GpuBufferSlice> light) {
        return NormalLighting.terrain(pass, pipeline, light.get());
    }
}
