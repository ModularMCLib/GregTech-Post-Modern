package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@NullMarked
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

    @Shadow
    protected abstract BufferBuilder getOrBeginLayer(Map<RenderType, BufferBuilder> layers,
                                                     SectionBufferBuilderPack buffers, RenderType layer);

    @WrapOperation(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderLiquid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
    private void gtpm$fluidLayer(BlockRenderDispatcher renderer, BlockPos pos, BlockAndTintGetter level,
                                 VertexConsumer consumer, BlockState block, FluidState fluid,
                                 Operation<Void> original) {
        if (consumer instanceof NormalBuffer buffer && NormalAtlas.contains(fluid, level, pos)) {
            var layer = buffer.gtpm$normalLayer();
            if (layer instanceof NormalBuffer normal) {
                normal.gtpm$surface(0);
                consumer = layer;
            }
        }
        original.call(renderer, pos, level, consumer, block, fluid);
    }

    @ModifyExpressionValue(method = "getOrBeginLayer",
                           at = @At(value = "NEW", target = "com/mojang/blaze3d/vertex/BufferBuilder"))
    private BufferBuilder gtpm$linkLayer(BufferBuilder original, Map<RenderType, BufferBuilder> layers,
                                         SectionBufferBuilderPack buffers, RenderType layer) {
        var normal = GTRenderTypes.normalLayer(layer);
        var buffer = (NormalBuffer) original;
        if (normal != null) {
            buffer.gtpm$setNormalLayer(() -> getOrBeginLayer(layers, buffers, normal));
        } else if (layer == RenderType.translucent()) {
            buffer.gtpm$setNormalLayer(() -> original);
        }
        return original;
    }
}
