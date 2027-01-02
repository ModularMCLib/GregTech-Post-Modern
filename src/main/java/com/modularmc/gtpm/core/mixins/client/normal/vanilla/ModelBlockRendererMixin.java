package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.NormalMesh;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.QuadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {

    @Shadow
    @Final
    private QuadInstance quadInstance;

    @Shadow
    private int tintCacheValue;

    @Unique
    private final NormalMesh gtpm$surface = new NormalMesh();

    @Inject(method = "putQuadWithTint", at = @At("HEAD"))
    private void gtpm$beforeTint(BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter level,
                                 BlockState state, BlockPos pos, BakedQuad quad, CallbackInfo ci) {
        if (level instanceof RenderSectionRegion) gtpm$surface.capture(quadInstance);
    }

    @ModifyArg(method = "putQuadWithTint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockQuadOutput;put(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    private QuadInstance gtpm$surface(QuadInstance source, @Local(argsOnly = true) BlockAndTintGetter level,
                                      @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) BakedQuad quad) {
        if (!(level instanceof RenderSectionRegion)) return source;
        int tint = quad.materialInfo().tintIndex() == -1 ? -1 : tintCacheValue;
        return gtpm$surface.encode(state, quad, source, tint);
    }
}
