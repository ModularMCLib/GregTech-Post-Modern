package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.SectionCompiler;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.BufferBuilder;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@NullMarked
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

    @Shadow
    protected abstract BufferBuilder getOrBeginLayer(Map<RenderType, BufferBuilder> layers,
                                                     SectionBufferBuilderPack buffers, RenderType layer);

    @ModifyExpressionValue(method = "getOrBeginLayer",
                           at = @At(value = "NEW", target = "com/mojang/blaze3d/vertex/BufferBuilder"))
    private BufferBuilder gtpm$linkLayer(BufferBuilder original, Map<RenderType, BufferBuilder> layers,
                                         SectionBufferBuilderPack buffers, RenderType layer) {
        var normal = GTRenderTypes.normalLayer(layer);
        if (normal != null) {
            ((NormalBuffer) (Object) original).gtpm$setNormalLayer(() -> getOrBeginLayer(layers, buffers, normal));
        }
        return original;
    }
}
