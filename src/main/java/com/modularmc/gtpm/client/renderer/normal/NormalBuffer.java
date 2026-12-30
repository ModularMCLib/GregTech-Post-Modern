package com.modularmc.gtpm.client.renderer.normal;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;

import java.util.function.Supplier;

/** 将原版区段的地形缓冲关联到同一次编译的法线层，避免通过线程状态推断当前渲染层。 */
@NullMarked
public interface NormalBuffer {

    /** 仅区段编译线程在构造不透明层时安装，首次分流时才分配目标缓冲。 */
    void gtpm$setNormalLayer(Supplier<VertexConsumer> layer);

    /** 只在当前批次内使用。未关联的物品、流体和半透明层保持原消费者。 */
    VertexConsumer gtpm$normalLayer();
}
