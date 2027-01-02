package com.modularmc.gtpm.core.mixins.iris;

import net.minecraft.client.renderer.texture.SpriteContents;

import com.mojang.blaze3d.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 仅在渲染线程切换 Iris 底色时借用原版动画帧，资源仍由方块图集持有。 */
@NullMarked
@Mixin(SpriteContents.AnimationState.class)
public interface AnimationStateAccessor {

    /** 按帧序号定位已上传的纹理。重载时必须释放引用，不得关闭视图或修改映射。 */
    @Accessor("frameTexturesByIndex")
    Int2ObjectMap<GpuTextureView> gtpm$frames();
}
