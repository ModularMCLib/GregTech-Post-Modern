package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.client.util.ModelEventHelper;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import org.jspecify.annotations.Nullable;

public class SimpleCoverRenderer implements ICoverRenderer {

    private TextureAtlasSprite sprite;
    private @Nullable TextureAtlasSprite emissiveSprite;

    public SimpleCoverRenderer(Identifier texture) {
        this(texture, null);
    }

    public SimpleCoverRenderer(Identifier texture, @Nullable Identifier emissiveTexture) {
        ModelEventHelper.registerAtlasStitchedEventListener(false, TextureAtlas.LOCATION_BLOCKS, event -> {
            var atlas = event.getAtlas();
            sprite = atlas.getSprite(texture);
            emissiveSprite = emissiveTexture == null ? atlas.getTextures().get(texture.withSuffix("_emissive")) :
                    atlas.getSprite(emissiveTexture);
        });
    }

    @Override
    public void renderCover(QuadCollection.Builder output, CoverBehavior cover, BlockPos pos, BlockAndTintGetter level,
                            RandomSource random) {
        Direction face = cover.attachedSide;
        output.addCulledFace(face, ICoverRenderer.face(COVER_OVERLAY_BOUNDS, face, sprite, 0));
        if (emissiveSprite != null) {
            output.addCulledFace(face, ICoverRenderer.face(COVER_OVERLAY_BOUNDS, face, emissiveSprite, 15));
        }
    }
}
