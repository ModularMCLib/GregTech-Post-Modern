package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.integration.sodium.NormalRegion;
import com.modularmc.gtpm.integration.sodium.NormalTranslucentMesh;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(value = RenderRegionManager.class, remap = false)
public abstract class RenderRegionManagerMixin {

    @WrapOperation(method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V",
                   at = @At(value = "INVOKE",
                            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;getMesh(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionMeshParts;"))
    private @Nullable BuiltSectionMeshParts gtpm$trackMesh(ChunkBuildOutput build, TerrainRenderPass pass,
                                                           Operation<@Nullable BuiltSectionMeshParts> original,
                                                           @Local(argsOnly = true) RenderRegion region) {
        var mesh = original.call(build, pass);
        if (pass == DefaultTerrainRenderPasses.TRANSLUCENT) {
            ((NormalRegion) region).gtpm$setNormalSection(build.section.getSectionIndex(),
                    mesh instanceof NormalTranslucentMesh);
        }
        return mesh;
    }
}
