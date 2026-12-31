package com.modularmc.gtpm.core.mixins.client.bloom;

import com.modularmc.gtpm.client.bloom.BloomFrame;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererBloomMixin {

    @WrapMethod(method = "renderLevel")
    private void gtpm$scopeWorldView(DeltaTracker timer, Operation<Void> original) {
        BloomFrame.enterView();
        try {
            original.call(timer);
        } finally {
            BloomFrame.leaveView();
        }
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void gtpm$beginWorld(DeltaTracker timer, CallbackInfo ci) {
        BloomFrame.begin();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                     shift = At.Shift.AFTER,
                     target = "Lnet/neoforged/neoforge/client/ClientHooks;dispatchRenderStage(Lnet/neoforged/neoforge/client/event/RenderLevelStageEvent$Stage;Lnet/minecraft/client/renderer/LevelRenderer;Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;ILnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;)V",
                     remap = false))
    private void gtpm$compositeBeforeHand(DeltaTracker timer, CallbackInfo ci) {
        BloomFrame.finish();
    }
}
