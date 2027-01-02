package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.core.util.extensions.BakedQuadExt;

import net.minecraft.client.resources.model.geometry.BakedQuad;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@NullMarked
@Mixin(BakedQuad.class)
public abstract class BakedQuadMixin implements BakedQuadExt {

    @Unique
    private @Nullable String gtpm$textureKey;

    @Override
    public void gtpm$setTextureKey(String key) {
        gtpm$textureKey = key;
    }

    @Override
    public @Nullable String gtpm$getTextureKey() {
        return gtpm$textureKey;
    }
}
