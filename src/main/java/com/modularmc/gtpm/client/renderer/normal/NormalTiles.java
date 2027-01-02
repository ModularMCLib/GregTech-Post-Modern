package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.renderer.texture.SpriteLoader;

import org.jspecify.annotations.NullMarked;

import java.util.BitSet;

/** 透明网格的贴图归属表。按拼图器的最小对齐单位索引，不保留任何精灵或原图引用。 */
@NullMarked
public final class NormalTiles {

    private final int columns;
    private final int rows;
    private final BitSet tiles;

    public NormalTiles(SpriteLoader.Preparations atlas) {
        int shift = atlas.mipLevel();
        columns = atlas.width() >> shift;
        rows = atlas.height() >> shift;
        tiles = new BitSet(columns * rows);
        for (var sprite : atlas.regions().values()) {
            var contents = sprite.contents();
            if (!BlockNormals.needsNormals(contents.name())) continue;
            int left = sprite.getX() >> shift;
            int right = ((sprite.getX() + contents.width() - 1) >> shift) + 1;
            int bottom = (sprite.getY() + contents.height() - 1) >> shift;
            for (int y = sprite.getY() >> shift; y <= bottom; y++) {
                tiles.set(y * columns + left, y * columns + right);
            }
        }
    }

    /** 取四个顶点的平均 UV，避免把恰好落在相邻精灵边界的单个顶点当作归属依据。 */
    public boolean contains(float u, float v) {
        return u >= 0 && u < 1 && v >= 0 && v < 1 && tiles.get((int) (v * rows) * columns + (int) (u * columns));
    }
}
