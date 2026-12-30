package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Supplier;

@NullMarked
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements NormalBuffer, VertexConsumer {

    @Unique
    private @Nullable Supplier<VertexConsumer> gtpm$normalLayer;

    @Override
    public void gtpm$setNormalLayer(Supplier<VertexConsumer> layer) {
        gtpm$normalLayer = layer;
    }

    @Override
    public VertexConsumer gtpm$normalLayer() {
        return gtpm$normalLayer == null ? this : gtpm$normalLayer.get();
    }
}
