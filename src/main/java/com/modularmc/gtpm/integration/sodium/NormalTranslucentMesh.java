package com.modularmc.gtpm.integration.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;

import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** 只标记含目标透明面的网格。沿用 Sodium 的原生缓冲，仍由编译结果统一释放。 */
@NullMarked
public final class NormalTranslucentMesh extends BuiltSectionMeshParts {

    private static final int STRIDE = CompactChunkVertex.STRIDE;
    private static final int UV = 12;
    private static final int MATERIAL = 18;
    private static final int NORMAL = 0x80;

    private NormalTranslucentMesh(BuiltSectionMeshParts mesh) {
        super(mesh.getVertexData(), mesh.getVertexSegments());
    }

    /** 在编译线程处理排序器最终写出的顶点，覆盖流体和被重新切分的面。 */
    public static @Nullable BuiltSectionMeshParts mark(@Nullable BuiltSectionMeshParts mesh, ChunkVertexType type) {
        var tiles = NormalAtlas.translucentTiles();
        if (mesh == null || tiles == null || type.getVertexFormat() != CompactChunkVertex.VERTEX_FORMAT) return mesh;

        var vertices = mesh.getVertexData().getDirectBuffer();
        boolean found = false;
        for (int start = 0; start + 4 * STRIDE <= vertices.limit(); start += 4 * STRIDE) {
            int u = 0, v = 0;
            for (int i = 0; i < 4; i++) {
                // 压缩 UV 的最高位是纹理收缩方向，低十五位为图集坐标。
                int offset = start + i * STRIDE + UV;
                u += vertices.getShort(offset) & 0x7fff;
                v += vertices.getShort(offset + Short.BYTES) & 0x7fff;
            }
            if (!tiles.contains(u / (4 * 32768f), v / (4 * 32768f))) continue;
            found = true;
            for (int i = 0; i < 4; i++) {
                int offset = start + i * STRIDE + MATERIAL;
                vertices.put(offset, (byte) (vertices.get(offset) | NORMAL));
            }
        }
        return found ? new NormalTranslucentMesh(mesh) : mesh;
    }
}
