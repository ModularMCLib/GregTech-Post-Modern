package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.client.util.TextureMetadataHelper;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.jspecify.annotations.NullMarked;

/**
 * 区段编译器每个实例复用一个工作面。LightCoordsUtil 的平滑光照只使用 UV2 每个 short 的低八位，
 * 高字节分别保存材质和发光面原有的环境遮蔽。透明排序、位置及打包精度不变。
 */
@NullMarked
public final class NormalMesh extends QuadInstance {

    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize();
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0);
    private static final int LIGHT = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV2);
    private static final int NORMAL = 1 << 12;
    private static final int EMISSION = 1 << 13;

    /** 保存染色前的明暗值，重放发光时可去除环境遮蔽。 */
    public void capture(QuadInstance source) {
        for (int i = 0; i < 4; i++) setColor(i, source.getColor(i));
    }

    /** 保留原版合并后的光照；材质与遮蔽写入副本，不修改复用中的原版实例。 */
    public QuadInstance encode(BlockState state, BakedQuad quad, QuadInstance source, int tint) {
        var material = quad.materialInfo();
        var sprite = material.sprite();
        int flags = NormalAtlas.contains(sprite) ?
                NORMAL | BlockSurface.packed(state, material.tintIndex(), sprite) << 8 : 0;
        boolean emissive = TextureMetadataHelper.hasBloom(sprite, state, material.lightEmission(), source);
        if (!emissive && flags == 0) return source;
        for (int i = 0; i < 4; i++) {
            int light = source.getLightCoordsWithEmission(i, material.lightEmission()) | flags;
            if (emissive) light |= EMISSION | ARGB.red(getColor(i)) << 24;
            setLightCoords(i, light);
            setColor(i, emissive ? tint : source.getColor(i));
        }
        return this;
    }

    @Override
    public int getLightCoordsWithEmission(int vertex, int emission) {
        return getLightCoords(vertex);
    }

    /** 流体与扩展几何不经过 ModelBlockRenderer，按实际输出的面中心识别其精灵。 */
    public static void markSprites(MeshData mesh) {
        var tiles = NormalAtlas.tiles();
        if (tiles == null) return;
        var vertices = mesh.vertexBuffer();
        for (int base = 0; base < vertices.limit(); base += STRIDE * 4) {
            if ((vertices.getInt(base + LIGHT) & NORMAL) != 0) continue;
            float u = 0, v = 0;
            for (int i = 0; i < 4; i++) {
                int offset = base + i * STRIDE + UV;
                u += vertices.getFloat(offset);
                v += vertices.getFloat(offset + Float.BYTES);
            }
            if (!tiles.contains(u * 0.25f, v * 0.25f)) continue;
            for (int i = 0; i < 4; i++) {
                int offset = base + i * STRIDE + LIGHT;
                vertices.putInt(offset, vertices.getInt(offset) | NORMAL);
            }
        }
    }
}
