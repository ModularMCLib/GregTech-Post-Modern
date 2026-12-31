package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL11C.GL_BYTE;

/** 沿用原版半透明区段的索引和排序。归属随顶点保存，重新排序无需重新判定或拆分绘制。 */
@NullMarked
public final class TranslucentBuffer extends VertexBuffer {

    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize();
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0);
    private static final int NORMAL = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.NORMAL);
    private static final int NORMAL_INDEX = DefaultVertexFormat.BLOCK.getElements().indexOf(VertexFormatElement.NORMAL);

    private boolean hasNormals;

    public TranslucentBuffer() {
        super(Usage.STATIC);
    }

    @Override
    public void upload(MeshData mesh) {
        var state = mesh.drawState();
        var tiles = NormalAtlas.translucentTiles();
        boolean block = state.format() == DefaultVertexFormat.BLOCK && state.mode() == VertexFormat.Mode.QUADS;
        boolean marked = block && tiles != null && mark(mesh.vertexBuffer(), state.vertexCount(), tiles);
        super.upload(mesh);
        if (block && marked != hasNormals && !isInvalid()) {
            // 上传结束时区段 VAO 和顶点缓冲仍处于绑定状态。把法线后的填充字节作为第四分量读取，
            // 不变更 BLOCK 格式、步长及原有三个分量。区段缓冲复用为普通材质时恢复原绑定。
            GlStateManager._vertexAttribPointer(NORMAL_INDEX, marked ? 4 : 3, GL_BYTE, true, STRIDE, NORMAL);
        }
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
            for (int i = quad; i < quad + 4; i++) {
                vertices.put(i * STRIDE + NORMAL + 3, (byte) (owned ? 127 : -127));
            }
        }
        return found;
    }

    /** 原版已绑定当前区段及透明程序。只临时切换着色器，原有混合、深度和输出目标保持不变。 */
    public boolean drawNormals(ShaderInstance original, Matrix4f view, Matrix4f projection, BlockPos origin,
                               double x, double y, double z) {
        if (!hasNormals || original != GameRenderer.getRendertypeTranslucentShader() ||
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
            draw();
        } finally {
            original.apply();
            NormalLighting.bind(previous, unit);
        }
        return true;
    }
}
