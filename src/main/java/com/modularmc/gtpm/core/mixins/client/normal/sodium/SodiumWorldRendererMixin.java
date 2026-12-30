package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.minecraft.client.renderer.RenderType;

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
    private RenderSectionManager renderSectionManager;

    @Inject(method = "drawChunkLayer", at = @At("RETURN"))
    private void gtpm$renderNormals(RenderType layer, ChunkRenderMatrices matrices, double x, double y, double z,
                                    CallbackInfo ci) {
        if (layer != RenderType.solid() || !NormalAtlas.drawLayers()) return;
        int texture = NormalAtlas.texture();
        int previous = NormalLighting.binding();
        try {
            if (texture != 0) NormalLighting.bind(texture);
            renderSectionManager.renderLayer(matrices, GTSodiumCompat.NORMAL_RENDER_PASS, x, y, z);
        } finally {
            if (texture != 0) NormalLighting.bind(previous);
        }
    }
}
