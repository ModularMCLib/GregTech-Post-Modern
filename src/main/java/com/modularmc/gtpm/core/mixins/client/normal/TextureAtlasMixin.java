package com.modularmc.gtpm.core.mixins.client.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.iris.IrisAlbedo;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@NullMarked
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {

    @Shadow
    @Final
    private Identifier location;

    @WrapOperation(method = "upload",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;createAnimationState(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;I)Lnet/minecraft/client/renderer/texture/SpriteContents$AnimationState;"))
    private SpriteContents.@Nullable AnimationState gtpm$trackFrames(TextureAtlasSprite sprite, GpuBufferSlice uniforms,
            int size, Operation<SpriteContents.@Nullable AnimationState> original) {
        var state = original.call(sprite, uniforms, size);
        if (state != null && location.equals(TextureAtlas.LOCATION_BLOCKS) && GTPM.MODS.IRIS.isLoaded()) {
            IrisAlbedo.track(sprite, state);
        }
        return state;
    }

    @Inject(method = "upload", at = @At("RETURN"))
    private void gtpm$atlasSize(SpriteLoader.Preparations atlas, CallbackInfo ci) {
        if (location.equals(TextureAtlas.LOCATION_BLOCKS)) NormalAtlas.stitched(atlas);
    }

    // Sodium 会在每个漫反射动画的 tick 结束时清除激活位，此处提前读取同一刻的可见性。
    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"))
    private void gtpm$animateNormals(CallbackInfo ci) {
        if (location.equals(TextureAtlas.LOCATION_BLOCKS)) NormalAtlas.cycle();
    }

    @Inject(method = "clearTextureData", at = @At("HEAD"))
    private void gtpm$releaseNormals(CallbackInfo ci) {
        if (location.equals(TextureAtlas.LOCATION_BLOCKS)) NormalAtlas.clear();
    }
}
