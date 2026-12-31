package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.BitSet;

/** 只用于原版区段的半透明缓冲。沿用原排序和索引，只在材质归属变化时分段。 */
@NullMarked
public final class TranslucentBuffer extends VertexBuffer {

    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize();
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0);

    private @Nullable BitSet normals;
    private VertexFormat.@Nullable IndexType type;
    private @Nullable IntArrayList ranges;

    public TranslucentBuffer() {
        super(Usage.STATIC);
    }

    @Override
    public void upload(MeshData mesh) {
        normals = null;
        ranges = null;
        var tiles = NormalAtlas.translucentTiles();
        var state = mesh.drawState();
        var indices = mesh.indexBuffer();
        if (tiles != null && indices != null && state.format() == DefaultVertexFormat.BLOCK &&
                state.mode() == VertexFormat.Mode.QUADS) {
            var vertices = mesh.vertexBuffer();
            for (int quad = 0; quad < state.vertexCount() / 4; quad++) {
                int start = quad * 4 * STRIDE + UV;
                float u = 0, v = 0;
                for (int i = 0; i < 4; i++) {
                    u += vertices.getFloat(start + i * STRIDE);
                    v += vertices.getFloat(start + i * STRIDE + Float.BYTES);
                }
                if (tiles.contains(u * 0.25f, v * 0.25f)) {
                    if (normals == null) normals = new BitSet();
                    normals.set(quad);
                }
            }
            type = state.indexType();
            sort(indices);
        }
        super.upload(mesh);
    }

    @Override
    public void uploadIndexBuffer(ByteBufferBuilder.Result result) {
        if (normals != null) sort(result.byteBuffer());
        super.uploadIndexBuffer(result);
    }

    private void sort(ByteBuffer indices) {
        if (normals == null || type == null) return;
        if (ranges == null) ranges = new IntArrayList();
        else ranges.clear();
        // 每段记录结束索引。首段从普通材质开始，第一面就带法线时允许首段长度为零。
        boolean normal = false;
        int count = indices.remaining() / type.bytes;
        for (int i = 0; i < count; i += 6) {
            int p = indices.position() + i * type.bytes;
            int vertex = type == VertexFormat.IndexType.SHORT ? Short.toUnsignedInt(indices.getShort(p)) :
                    indices.getInt(p);
            if (normals.get(vertex / 4) != normal) {
                ranges.add(i);
                normal = !normal;
            }
        }
        ranges.add(count);
    }

    /** 原版已绑定当前区段及透明程序。只临时切换着色器，原有混合、深度和输出目标保持不变。 */
    public boolean drawNormals(ShaderInstance original, Matrix4f view, Matrix4f projection, BlockPos origin,
                               double x, double y, double z) {
        if (ranges == null || type == null || original != GameRenderer.getRendertypeTranslucentShader() ||
                NormalAtlas.texture() == 0 || !NormalAtlas.drawLayers())
            return false;
        var shader = NormalLighting.shader(0, true);
        if (shader == null || shader.CHUNK_OFFSET == null) return false;

        int unit = GlStateManager._getActiveTexture();
        int previous = NormalLighting.binding();
        try {
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, view, projection, Minecraft.getInstance().getWindow());
            shader.CHUNK_OFFSET.set((float) (origin.getX() - x), (float) (origin.getY() - y),
                    (float) (origin.getZ() - z));
            shader.apply();
            int start = 0;
            for (int i = 0; i < ranges.size(); i++) {
                int end = ranges.getInt(i);
                if (end > start) {
                    ProgramManager.glUseProgram((i & 1) == 0 ? original.getId() : shader.getId());
                    GlStateManager._drawElements(VertexFormat.Mode.QUADS.asGLMode, end - start, type.asGLType,
                            (long) start * type.bytes);
                }
                start = end;
            }
        } finally {
            original.apply();
            NormalLighting.bind(previous, unit);
        }
        return true;
    }
}
