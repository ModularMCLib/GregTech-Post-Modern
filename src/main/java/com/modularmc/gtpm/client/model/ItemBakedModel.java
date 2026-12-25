package com.modularmc.gtpm.client.model;

import com.lowdragmc.lowdraglib2.client.model.ModelFactory;

import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.PoseStack;

@OnlyIn(Dist.CLIENT)
public interface ItemBakedModel extends BakedModel {

    @Override
    default boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    default boolean isGui3d() {
        return true;
    }

    @Override
    default boolean usesBlockLight() {
        return true;
    }

    @Override
    default boolean isCustomRenderer() {
        return false;
    }

    @Override
    default TextureAtlasSprite getParticleIcon() {
        return ModelFactory.getBlockSprite(MissingTextureAtlasSprite.getLocation());
    }

    @Override
    default BakedModel applyTransform(ItemDisplayContext displayContext, PoseStack poseStack, boolean leftHand) {
        ModelFactory.MODEL_TRANSFORM_BLOCK.getTransform(displayContext).apply(leftHand, poseStack);
        return this;
    }

    @Override
    default ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
