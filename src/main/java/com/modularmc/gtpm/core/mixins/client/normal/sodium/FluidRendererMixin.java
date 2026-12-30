package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.neoforge.render.FluidRendererImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FluidState;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(value = FluidRendererImpl.class, remap = false)
public abstract class FluidRendererMixin {

    // 流体走独立的网格入口。半透明流体已经随原层采样法线，实体流体只需改写目标缓冲。
    @WrapOperation(method = "render",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;"))
    private ChunkModelBuilder gtpm$fluidLayer(ChunkBuildBuffers buffers, Material material,
                                              Operation<ChunkModelBuilder> original,
                                              @Local(argsOnly = true) LevelSlice level,
                                              @Local(argsOnly = true) FluidState fluid,
                                              @Local(argsOnly = true, ordinal = 0) BlockPos pos) {
        if (!material.isTranslucent() && NormalAtlas.contains(fluid, level, pos)) {
            return buffers.get(GTSodiumCompat.NORMAL_RENDER_PASS);
        }
        return original.call(buffers, material);
    }
}
