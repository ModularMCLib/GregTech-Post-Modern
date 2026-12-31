package com.modularmc.gtpm.core.mixins.client.bloom;

import com.modularmc.gtpm.client.bloom.EmissiveSection;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelBlockRenderer.class)
public class ModelBlockRendererMixin {

    @Unique
    private static final float[] gtpm$unshaded = { 1, 1, 1, 1 };
    @Unique
    private static final int[] gtpm$fullLight = {
            LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT
    };

    @WrapOperation(method = "putQuadData",
                   at = @At(value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V"))
    private void gtceu$copyBloomQuads(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad,
                                      float[] colorMuls, float red, float green, float blue,
                                      float alpha, int[] combinedLights, int combinedOverlay, boolean mulColor,
                                      Operation<Void> original, @Local(argsOnly = true) BlockState state) {
        original.call(consumer, pose, quad, colorMuls, red, green, blue, alpha, combinedLights, combinedOverlay,
                mulColor);

        var emission = EmissiveSection.forQuad(quad, state, combinedLights);
        if (emission != null) {
            original.call(emission, pose, quad, gtpm$unshaded, red, green, blue, alpha, gtpm$fullLight, combinedOverlay,
                    mulColor);
        }
    }
}
