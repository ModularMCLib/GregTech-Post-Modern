package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.TranslucentBuffer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

import com.mojang.blaze3d.vertex.VertexBuffer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Function;

@NullMarked
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin {

    // 只替换半透明缓冲的构造函数，不增加区段缓冲，也不影响其他层的生命周期。
    @ModifyArg(method = "<init>",
               index = 1,
               at = @At(value = "INVOKE",
                        target = "Ljava/util/stream/Collectors;toMap(Ljava/util/function/Function;Ljava/util/function/Function;)Ljava/util/stream/Collector;",
                        remap = false))
    private static Function<RenderType, VertexBuffer> gtpm$translucentBuffer(Function<RenderType, VertexBuffer> factory) {
        return layer -> layer == RenderType.translucent() ? new TranslucentBuffer() : factory.apply(layer);
    }
}
