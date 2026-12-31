package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;

import net.minecraft.client.renderer.RenderType;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(RenderType.class)
public abstract class RenderTypeMixin {

    @ModifyExpressionValue(method = "<clinit>",
                           at = @At(value = "INVOKE",
                                    target = "Lcom/google/common/collect/ImmutableList;of(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList;",
                                    remap = false))
    private static ImmutableList<RenderType> gtpm$normalLayers(ImmutableList<RenderType> layers) {
        return ImmutableList.<RenderType>builder().addAll(layers).add(GTRenderTypes.NORMAL_SOLID,
                GTRenderTypes.NORMAL_MIPPED, GTRenderTypes.NORMAL_CUTOUT).build();
    }
}
