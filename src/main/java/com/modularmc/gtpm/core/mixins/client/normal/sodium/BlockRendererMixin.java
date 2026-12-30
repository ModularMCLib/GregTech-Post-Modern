package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@NullMarked
@Mixin(value = BlockRenderer.class, remap = false)
public abstract class BlockRendererMixin {

    // 以降级后的实际层为准。仍需排序的面留在半透明缓冲，已降级的矿脉等交给不透明法线层。
    @ModifyArg(method = "bufferQuad",
               at = @At(value = "INVOKE",
                        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;"))
    private TerrainRenderPass gtpm$routeQuad(TerrainRenderPass pass, @Local @Nullable TextureAtlasSprite sprite) {
        if (sprite != null && (pass == DefaultTerrainRenderPasses.SOLID ||
                pass == DefaultTerrainRenderPasses.CUTOUT) && NormalAtlas.contains(sprite)) {
            return GTSodiumCompat.NORMAL_RENDER_PASS;
        }
        return pass;
    }
}
