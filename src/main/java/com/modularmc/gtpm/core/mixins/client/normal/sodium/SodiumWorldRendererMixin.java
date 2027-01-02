package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.gl.device.RenderDevice;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;

import com.mojang.blaze3d.textures.GpuSampler;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@NullMarked
@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {

    @Shadow
    private FogParameters lastFogParameters;

    @Inject(method = "drawChunkLayer", at = @At("RETURN"))
    private void gtpm$renderNormals(ChunkSectionLayerGroup group, ChunkRenderMatrices matrices,
                                    double x, double y, double z, GpuSampler sampler, CallbackInfo ci) {
        if (group != ChunkSectionLayerGroup.OPAQUE || !NormalAtlas.drawLayers()) return;
        var renderer = (SodiumWorldRenderer) (Object) this;
        try (var commands = RenderDevice.INSTANCE.createCommandList();
                var binding = NormalAtlas.texture() == 0 ? null : NormalLighting.bind()) {
            renderer.renderLayer(commands, matrices, GTSodiumCompat.NORMAL_RENDER_PASS, x, y, z,
                    lastFogParameters, sampler);
        }
    }
}
