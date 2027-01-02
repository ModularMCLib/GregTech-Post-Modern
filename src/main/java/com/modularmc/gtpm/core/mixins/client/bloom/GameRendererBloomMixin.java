package com.modularmc.gtpm.core.mixins.client.bloom;

import com.modularmc.gtpm.client.bloom.BloomFrame;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererBloomMixin {

    @WrapOperation(method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;extractLevel(Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/Camera;F)V"))
    private void gtpm$extractWorld(LevelRenderer renderer, DeltaTracker timer, Camera camera, float partial,
                                   Operation<Void> original) {
        BloomFrame.extract(camera, () -> original.call(renderer, timer, camera, partial));
    }

    @WrapMethod(method = "renderLevel")
    private void gtpm$scopeWorldView(DeltaTracker timer, Operation<Void> original) {
        BloomFrame.enterView();
        try {
            BloomFrame.begin();
            original.call(timer);
        } finally {
            BloomFrame.leaveView();
        }
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setProjectionMatrix(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/ProjectionType;)V"))
    private void gtpm$compositeBeforeHand(DeltaTracker timer, CallbackInfo ci) {
        BloomFrame.finish();
    }
}
