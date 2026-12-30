package com.modularmc.gtpm.api.client.bloom;

import com.modularmc.gtpm.client.bloom.BloomFrame;
import com.modularmc.gtpm.client.renderer.lod.ProjectedSize;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * 主世界视图的即时发光入口。实体、方块实体及独立特效共用这一窗口，避免为泛光重新计算顶点。
 * 仅在渲染线程、世界绘制开始至 {@link CollectBloomEvent} 分发结束之间提交。
 * 发光层只写颜色，按世界深度测试，使用未预乘的颜色和透明度。禁止跨帧保存入口、事件或消费者。
 * 每次申请后立即写完完整图元，在下一次申请前结束写入。不得自行结束或上传返回的缓冲。
 */
@NullMarked
@FunctionalInterface
public interface DynamicBloom {

    /** 不可收集时共享此入口。镜像直接返回本体消费者，独立提交返回空值。 */
    DynamicBloom INACTIVE = style -> null;

    /** 获取当前渲染视图的入口。泛光关闭、光影包启用、阴影绘制或窗口外均返回 {@link #INACTIVE}。 */
    static DynamicBloom current() {
        return BloomFrame.submissions();
    }

    /** 获取主视图本帧共用的投影尺寸，供本体和发光层统一选档。没有主视图时返回空值。 */
    static @Nullable ProjectedSize projection() {
        return BloomFrame.projection();
    }

    /**
     * 仅提交发光几何，不绘制本体。不可收集时返回空值，调用方应跳过顶点计算。
     * 按相机相对坐标提交位置和颜色，带纹理时还需要 UV0。忽略光照、叠加纹理和法线。
     * 提交不完整的顶点或在窗口外继续写入已失效的消费者可能抛出 {@link IllegalStateException}。
     */
    @Nullable
    VertexConsumer emit(EmissionStyle style);

    /**
     * 用相同顶点同时写入本体与发光层。本体保留所有属性，调用方仍负责按原有时机提交本体批次。
     * 不可收集时原样返回非空的 ordinary，不创建镜像消费者。写入约束与 {@link #emit} 相同。
     */
    default VertexConsumer mirror(VertexConsumer ordinary, EmissionStyle style) {
        var emission = emit(style);
        return emission == null ? ordinary : VertexMultiConsumer.create(ordinary, emission);
    }
}
