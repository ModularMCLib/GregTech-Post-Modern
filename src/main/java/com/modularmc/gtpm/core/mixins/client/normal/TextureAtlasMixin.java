package com.modularmc.gtpm.core.mixins.client.normal;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;

import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import org.jspecify.annotations.NullMarked;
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
    private ResourceLocation location;

    @Inject(method = "upload", at = @At("RETURN"))
    private void gtpm$atlasSize(SpriteLoader.Preparations atlas, CallbackInfo ci) {
        if (location.equals(InventoryMenu.BLOCK_ATLAS))
            NormalAtlas.stitched(atlas.width(), atlas.height(), atlas.mipLevel());
    }

    // Sodium 会在每个漫反射动画的 tick 结束时清除激活位，此处提前读取同一刻的可见性。
    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"))
    private void gtpm$animateNormals(CallbackInfo ci) {
        if (location.equals(InventoryMenu.BLOCK_ATLAS)) NormalAtlas.cycle();
    }

    @Inject(method = "clearTextureData", at = @At("HEAD"))
    private void gtpm$releaseNormals(CallbackInfo ci) {
        if (location.equals(InventoryMenu.BLOCK_ATLAS)) NormalAtlas.clear();
    }
}
