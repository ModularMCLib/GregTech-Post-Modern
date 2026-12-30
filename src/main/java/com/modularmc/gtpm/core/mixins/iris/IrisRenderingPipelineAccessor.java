package com.modularmc.gtpm.core.mixins.iris;

import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.targets.RenderTargets;

import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 仅在渲染线程借用当前光影管线的目标。切换维度或重载光影后不得继续使用。 */
@NullMarked
@Mixin(value = IrisRenderingPipeline.class, remap = false)
public interface IrisRenderingPipelineAccessor {

    /** 由 Iris 持有，调用方只能在当前世界绘制阶段查询，不能释放或改写其附件。 */
    @Accessor("renderTargets")
    RenderTargets gtpm$getRenderTargets();

    /** 仅在 Iris 开始世界绘制后至 finalizeLevelRendering 入口之间为真。 */
    @Accessor("isRenderingWorld")
    boolean gtpm$isRenderingWorld();
}
