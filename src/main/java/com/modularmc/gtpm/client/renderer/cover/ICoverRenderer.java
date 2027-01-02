package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.api.cover.CoverBehavior;

import com.modularmc.mmclutils.client.model.QuadUtils;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

/** Extract static cover faces once on the client thread. Only finished geometry is sent to mesh workers. */
public interface ICoverRenderer {

    AABB COVER_OVERLAY_BOUNDS = new AABB(0, 0, 0, 1, 1, 1).inflate(0.008f);

    /** Append the cover's visible faces, preserving the culling direction of each face. */
    void renderCover(QuadCollection.Builder output, CoverBehavior cover, BlockPos pos, BlockAndTintGetter level,
                     RandomSource random);

    /** Facades can replace the front surface of the supporting plate. */
    default boolean shouldRenderBackPlateForSide(CoverBehavior cover, Direction side) {
        return true;
    }

    /** Bake a cover material using the sprite's atlas and transparency, including the emission of lit overlays. */
    static BakedQuad face(AABB bounds, Direction side, TextureAtlasSprite sprite, int light) {
        var material = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), sprite.transparency(),
                -1, light == 0, light, true);
        return QuadUtils.boxFace(bounds, side, material, BlockModelRotation.IDENTITY, light, true).quad();
    }
}
