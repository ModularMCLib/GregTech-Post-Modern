package com.modularmc.gtpm.client.model.ctm;

import com.modularmc.gtpm.client.util.ModelEventHelper;

import com.modularmc.mmclutils.client.model.ConnectedTextureUtils;
import com.modularmc.mmclutils.client.model.ConnectedTextureUtils.Tile;
import com.modularmc.mmclutils.client.model.QuadUtils.Face;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.BakedQuad.MaterialInfo;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

public final class CTMMeshBuilder {

    // Connection sprites are selected at mesh time and can differ from the base sprite in either flag.
    public static final int REPLACEMENT_FLAGS = BakedQuad.FLAG_ANIMATED | BakedQuad.FLAG_TRANSLUCENT;

    private CTMMeshBuilder() {}

    /** Connection indices are stored by row, then column, just like the submap grids. */
    public static @Nullable Iterable<Face> connectedFaces(BlockAndTintGetter level, BlockPos pos,
                                                         BlockState state, Face face) {
        if (face.cullFace() == null) return null;
        var info = face.quad().materialInfo();
        var sprite = ModelEventHelper.connectionSprite(info.sprite().contents().name());
        if (sprite == null) return null;

        var connections = TextureConnections.getInstance();
        connections.fillSubmapCache(level, pos, state, face.cullFace());
        var replacement = withSprite(info, sprite);
        return ConnectedTextureUtils.quadrants(face,
                tile(connections, 0, 0, info, replacement), tile(connections, 0, 1, info, replacement),
                tile(connections, 1, 0, info, replacement), tile(connections, 1, 1, info, replacement));
    }

    private static Tile tile(TextureConnections connections, int row, int column, MaterialInfo original,
                             MaterialInfo replacement) {
        var region = connections.getSubmapFor(row, column).unitScale();
        float u = region.getXOffset();
        float v = region.getYOffset();
        return new Tile(connections.isDefaultTexture(row, column) ? original : replacement,
                u, v, u + region.getWidth(), v + region.getHeight());
    }

    public static MaterialInfo withSprite(MaterialInfo source, TextureAtlasSprite sprite) {
        return MaterialInfo.of(new Material.Baked(sprite, false), sprite.transparency(), source.tintIndex(),
                source.shade(), source.lightEmission(), source.ambientOcclusion());
    }
}
