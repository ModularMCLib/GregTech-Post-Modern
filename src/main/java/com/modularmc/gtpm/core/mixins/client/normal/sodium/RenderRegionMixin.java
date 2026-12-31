package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.integration.sodium.NormalRegion;

import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;

import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;

@NullMarked
@Mixin(value = RenderRegion.class, remap = false)
public abstract class RenderRegionMixin implements NormalRegion {

    @Unique
    private final BitSet gtpm$normalSections = new BitSet(RenderRegion.REGION_SIZE);

    @Override
    public void gtpm$setNormalSection(int section, boolean present) {
        gtpm$normalSections.set(section, present);
    }

    @Override
    public boolean gtpm$hasNormalSections() {
        return !gtpm$normalSections.isEmpty();
    }

    @Inject(method = "removeSection", at = @At("HEAD"))
    private void gtpm$removeSection(RenderSection section, CallbackInfo ci) {
        gtpm$normalSections.clear(section.getSectionIndex());
    }
}
