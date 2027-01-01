package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.BlockSurface;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {

    // 在泛光复制前只替换本体目的地，原始模型的光照、染色与法线保持不变。
    @ModifyReceiver(method = "putQuadData",
                    at = @At(value = "INVOKE",
                             target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V"))
    private VertexConsumer gtpm$routeQuad(VertexConsumer original, PoseStack.Pose pose, BakedQuad quad,
                                          float[] brightness, float red, float green, float blue, float alpha,
                                          int[] lights, int overlay, boolean useColor,
                                          @Local(argsOnly = true) BlockState state) {
        if (!(original instanceof NormalBuffer buffer) || !NormalAtlas.contains(quad.getSprite())) return original;
        var layer = buffer.gtpm$normalLayer();
        if (!(layer instanceof NormalBuffer target)) return original;
        target.gtpm$surface(BlockSurface.packed(state, quad.getTintIndex(), quad.getSprite()));
        return layer;
    }
}
