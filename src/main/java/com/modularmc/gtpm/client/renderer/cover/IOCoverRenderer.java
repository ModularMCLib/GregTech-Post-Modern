package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.cover.IIOCover;
import com.modularmc.gtpm.client.util.ModelEventHelper;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import org.jspecify.annotations.Nullable;

public class IOCoverRenderer implements ICoverRenderer {

    public static final IOCoverRenderer PUMP_LIKE_COVER_RENDERER = new IOCoverRenderer(
            GTPM.id("block/cover/pump"), GTPM.id("block/cover/pump_inverted"), null, null);

    private @Nullable TextureAtlasSprite overlaySprite;
    private @Nullable TextureAtlasSprite invertedOverlaySprite;
    private @Nullable TextureAtlasSprite emissiveOverlaySprite;
    private @Nullable TextureAtlasSprite invertedEmissiveOverlaySprite;

    public IOCoverRenderer(@Nullable Identifier overlay, @Nullable Identifier invertedOverlay,
                           @Nullable Identifier emissiveOverlay, @Nullable Identifier invertedEmissiveOverlay) {
        ModelEventHelper.registerAtlasStitchedEventListener(false, TextureAtlas.LOCATION_BLOCKS, event -> {
            var atlas = event.getAtlas();
            if (overlay != null) overlaySprite = atlas.getSprite(overlay);
            if (invertedOverlay != null) invertedOverlaySprite = atlas.getSprite(invertedOverlay);
            if (emissiveOverlay != null) emissiveOverlaySprite = atlas.getSprite(emissiveOverlay);
            if (invertedEmissiveOverlay != null) invertedEmissiveOverlaySprite = atlas.getSprite(invertedEmissiveOverlay);
        });
    }

    @Override
    public void renderCover(QuadCollection.Builder output, CoverBehavior cover, BlockPos pos, BlockAndTintGetter level,
                            RandomSource random) {
        if (!(cover instanceof IIOCover io)) return;
        boolean inverted = io.getIo() != IO.OUT;
        var face = cover.attachedSide;
        var overlay = inverted && invertedOverlaySprite != null ? invertedOverlaySprite : overlaySprite;
        var emissive = inverted && invertedEmissiveOverlaySprite != null ? invertedEmissiveOverlaySprite : emissiveOverlaySprite;
        if (overlay != null) output.addCulledFace(face, ICoverRenderer.face(COVER_OVERLAY_BOUNDS, face, overlay, 0));
        if (emissive != null) output.addCulledFace(face, ICoverRenderer.face(COVER_OVERLAY_BOUNDS, face, emissive, 15));
    }
}
