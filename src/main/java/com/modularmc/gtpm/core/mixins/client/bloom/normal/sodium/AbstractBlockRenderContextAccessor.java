package com.modularmc.gtpm.core.mixins.client.bloom.normal.sodium;

import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.render.frapi.render.AbstractBlockRenderContext;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 仅在当前区段编译线程读取正在处理的面，返回的数据随下一次着色被覆盖。 */
@Mixin(value = AbstractBlockRenderContext.class, remap = false)
public interface AbstractBlockRenderContextAccessor {

    /** 当前面的环境光，与着色前的模型顶点一一对应。 */
    @Accessor("quadLightData")
    QuadLightData gtpm$getQuadLightData();

    /** 当前方块状态，用于区分主动关闭泛光的灯。 */
    @Accessor("state")
    BlockState gtpm$getState();
}
