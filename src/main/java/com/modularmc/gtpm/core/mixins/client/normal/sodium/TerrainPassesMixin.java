package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;

import org.apache.commons.lang3.ArrayUtils;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@NullMarked
@Mixin(value = DefaultTerrainRenderPasses.class, remap = false)
public abstract class TerrainPassesMixin {

    @Shadow
    @Final
    @Mutable
    public static TerrainRenderPass[] ALL;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void gtpm$addNormalPass(CallbackInfo ci) {
        ALL = ArrayUtils.add(ALL, GTSodiumCompat.NORMAL_RENDER_PASS);
    }
}
