package com.modularmc.gtpm.core.mixins.client.bloom;

import com.modularmc.gtpm.client.bloom.EmissiveSection;

import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent.AdditionalSectionRenderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(SectionCompiler.class)
public abstract class RebuildTaskMixin {

    @WrapMethod(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;")
    private SectionCompiler.Results gtpm$compileEmission(SectionPos pos, RenderChunkRegion region,
                                                         VertexSorting sorting,
                                                         SectionBufferBuilderPack buffers,
                                                         List<AdditionalSectionRenderer> renderers,
                                                         Operation<SectionCompiler.Results> original) {
        var emission = new EmissiveSection(buffers);
        try (var capture = emission.capture()) {
            var result = original.call(pos, region, sorting, buffers, renderers);
            emission.finish(result);
            return result;
        }
    }
}
