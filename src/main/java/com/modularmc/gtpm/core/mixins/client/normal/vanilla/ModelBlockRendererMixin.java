package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@NullMarked
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {

    // 在泛光复制前只替换本体目的地，原始模型的光照、染色与法线保持不变。
    @ModifyVariable(method = "putQuadData", at = @At("HEAD"), argsOnly = true)
    private VertexConsumer gtpm$routeQuad(VertexConsumer original, @Local(argsOnly = true) BakedQuad quad) {
        return original instanceof NormalBuffer buffer && NormalAtlas.contains(quad.getSprite()) ?
                buffer.gtpm$normalLayer() : original;
    }
}
