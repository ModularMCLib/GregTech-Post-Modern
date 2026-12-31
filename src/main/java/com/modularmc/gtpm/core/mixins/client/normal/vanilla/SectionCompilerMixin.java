package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Map;

@NullMarked
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

    @Shadow
    protected abstract BufferBuilder getOrBeginLayer(Map<RenderType, BufferBuilder> layers,
                                                     SectionBufferBuilderPack buffers, RenderType layer);

    @ModifyArg(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",
               index = 2,
               at = @At(value = "INVOKE",
                        target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderLiquid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
    private VertexConsumer gtpm$fluidLayer(BlockPos pos, BlockAndTintGetter level, VertexConsumer original,
                                           BlockState block, FluidState fluid, @Local RenderType layer) {
        if (layer != RenderType.translucent() && original instanceof NormalBuffer buffer &&
                NormalAtlas.contains(fluid, level, pos)) {
            return buffer.gtpm$normalLayer();
        }
        return original;
    }

    @ModifyExpressionValue(method = "getOrBeginLayer",
                           at = @At(value = "NEW", target = "com/mojang/blaze3d/vertex/BufferBuilder"))
    private BufferBuilder gtpm$linkLayer(BufferBuilder original, Map<RenderType, BufferBuilder> layers,
                                         SectionBufferBuilderPack buffers, RenderType layer) {
        var normal = GTRenderTypes.normalLayer(layer);
        if (normal != null) {
            ((NormalBuffer) (Object) original).gtpm$setNormalLayer(() -> getOrBeginLayer(layers, buffers, normal));
        }
        return original;
    }
}
