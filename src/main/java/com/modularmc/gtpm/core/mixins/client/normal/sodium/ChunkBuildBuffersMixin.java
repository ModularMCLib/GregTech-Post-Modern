package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.integration.sodium.NormalTranslucentMesh;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(value = ChunkBuildBuffers.class, remap = false)
public abstract class ChunkBuildBuffersMixin {

    @Shadow
    @Final
    private ChunkVertexType vertexType;

    @ModifyReturnValue(method = "createMesh", at = @At("RETURN"))
    private @Nullable BuiltSectionMeshParts gtpm$markMesh(@Nullable BuiltSectionMeshParts mesh,
                                                          @Local(argsOnly = true) TerrainRenderPass pass) {
        return pass == DefaultTerrainRenderPasses.TRANSLUCENT ? NormalTranslucentMesh.mark(mesh, vertexType) : mesh;
    }

    @ModifyReturnValue(method = "createModifiedTranslucentMesh", at = @At("RETURN"))
    private @Nullable BuiltSectionMeshParts gtpm$markSplitMesh(@Nullable BuiltSectionMeshParts mesh) {
        return NormalTranslucentMesh.mark(mesh, vertexType);
    }
}
