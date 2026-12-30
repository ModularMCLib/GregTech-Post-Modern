package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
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

    // 使用降级前的材质判断半透明面。只改目标缓冲，保留原材质位、精灵跟踪与后续泛光复制。
    @ModifyArg(method = "bufferQuad",
               at = @At(value = "INVOKE",
                        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;"))
    private TerrainRenderPass gtpm$routeQuad(TerrainRenderPass pass, @Local(argsOnly = true) Material material,
                                             @Local @Nullable TextureAtlasSprite sprite) {
        if (sprite != null && (material.pass == DefaultTerrainRenderPasses.SOLID ||
                material.pass == DefaultTerrainRenderPasses.CUTOUT) && NormalAtlas.contains(sprite)) {
            return GTSodiumCompat.NORMAL_RENDER_PASS;
        }
        return pass;
    }
}
