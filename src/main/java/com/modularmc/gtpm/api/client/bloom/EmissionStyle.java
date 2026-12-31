package com.modularmc.gtpm.api.client.bloom;

import net.minecraft.resources.ResourceLocation;

import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * 发光副本的不可变绘制规格，可以作为常量复用。只描述几何和采样，不能更换着色器、深度状态或输出目标。
 *
 * @param mode    本次提交的图元模式。线段和线带使用单像素原生线，不做原版粗线的顶点扩展。
 * @param texture 纹理文件或图集的位置，纯色时为 {@code null}。使用图集时传入映射后的 UV0。
 * @param cull    是否剔除背面
 */
@NullMarked
public record EmissionStyle(VertexFormat.Mode mode, @Nullable ResourceLocation texture, boolean cull) {

    /** 纯色几何只需位置和未预乘的顶点颜色。 */
    public EmissionStyle(VertexFormat.Mode mode, boolean cull) {
        this(mode, null, cull);
    }

    /** 连续图元的每次提交都从新批次开始，独立图元按相邻顺序合并，保留透明混合顺序。 */
    public boolean canBatchWith(EmissionStyle next) {
        return !mode.connectedPrimitives && equals(next);
    }
}
