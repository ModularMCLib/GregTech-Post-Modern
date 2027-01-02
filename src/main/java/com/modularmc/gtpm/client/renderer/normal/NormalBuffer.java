package com.modularmc.gtpm.client.renderer.normal;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/** 将原版区段的地形缓冲关联到同一次编译的法线层，避免通过线程状态推断当前渲染层。 */
@NullMarked
public interface NormalBuffer {

    /** 区段编译线程在创建地形层时安装。透明层保留原缓冲，不透明层首次分流时再分配。 */
    void gtpm$setNormalLayer(Supplier<VertexConsumer> layer);

    /** 只在当前批次内使用。物品等未关联地形层的消费者返回空。 */
    @Nullable
    VertexConsumer gtpm$normalLayer();

    /** 区段编译线程在提交目标面之前记录四位材质，零用于流体。仅影响本次编译的 BLOCK 顶点。 */
    void gtpm$surface(int material);
}
