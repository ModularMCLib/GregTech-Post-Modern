package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL11C.GL_BYTE;

/** 附着于区段原有的顶点缓冲。半透明面沿用原有索引和排序，无需拆分绘制。 */
@NullMarked
public final class NormalMesh {

    /** 区段只在构造时关联一次材质信息，上传和绘制均由渲染线程使用，随缓冲一起释放。 */
    public interface Owner {

        /** 在区段建立时传入是否需要透明面排序，不改变缓冲的类型或所有权。 */
        void gtpm$attachNormals(boolean sorted);

        /** 返回当前缓冲的材质信息。未关联的普通渲染层返回空。 */
        @Nullable
        NormalMesh gtpm$normalMesh();
    }

    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize();
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0);
    private static final int NORMAL = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.NORMAL);
    private static final int NORMAL_INDEX = DefaultVertexFormat.BLOCK.getElements().indexOf(VertexFormatElement.NORMAL);

    private final boolean sorted;
    private boolean hasNormals;

    public NormalMesh(boolean sorted) {
        this.sorted = sorted;
    }

    /** 上传前判定是否需要读取第四分量。只有混合透明面需要逐面检查归属。 */
    public boolean prepare(MeshData mesh) {
        var state = mesh.drawState();
        if (state.format() != DefaultVertexFormat.BLOCK || state.mode() != VertexFormat.Mode.QUADS) return false;
        if (!sorted) return true;
        var tiles = NormalAtlas.translucentTiles();
        return tiles != null && mark(mesh.vertexBuffer(), state.vertexCount(), tiles);
    }

    /** 上传完成后区段 VAO 仍然绑定。仅切换法线后的填充字节，不改变步长和原有分量。 */
    public void bind(boolean marked) {
        if (marked == hasNormals) return;
        GlStateManager._vertexAttribPointer(NORMAL_INDEX, marked ? 4 : 3, GL_BYTE, true, STRIDE, NORMAL);
        hasNormals = marked;
    }

    private static boolean mark(ByteBuffer vertices, int count, NormalTiles tiles) {
        boolean found = false;
        for (int quad = 0; quad < count; quad += 4) {
            float u = 0, v = 0;
            for (int i = 0; i < 4; i++) {
                int offset = (quad + i) * STRIDE + UV;
                u += vertices.getFloat(offset);
                v += vertices.getFloat(offset + Float.BYTES);
            }
            boolean owned = tiles.contains(u * 0.25f, v * 0.25f);
            if (!found) {
                if (!owned) continue;
                // 直到遇到第一个目标面才回填之前的顶点，纯普通区段不写缓冲。
                for (int i = 0; i < quad; i++) vertices.put(i * STRIDE + NORMAL + 3, (byte) -127);
                found = true;
            }
            if (!owned) {
                for (int i = quad; i < quad + 4; i++) vertices.put(i * STRIDE + NORMAL + 3, (byte) -127);
            }
        }
        return found;
    }

    /** 原版已绑定当前区段及透明程序。只临时切换着色器，原有混合、深度和输出目标保持不变。 */
    public boolean drawNormals(ShaderInstance original, Matrix4f view, Matrix4f projection, BlockPos origin,
                               double x, double y, double z, Runnable draw) {
        if (!sorted || !hasNormals || original != GameRenderer.getRendertypeTranslucentShader() ||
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
            draw.run();
        } finally {
            original.apply();
            NormalLighting.bind(previous, unit);
        }
        return true;
    }
}
