package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.NormalBuffer;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@NullMarked
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements NormalBuffer, VertexConsumer {

    @Shadow
    private int vertices;
    @Shadow
    @Final
    private VertexFormat format;

    @Unique
    private @Nullable Supplier<VertexConsumer> gtpm$normalLayer;
    @Unique
    private @Nullable ByteArrayList gtpm$surfaces;

    @Override
    public void gtpm$setNormalLayer(Supplier<VertexConsumer> layer) {
        gtpm$normalLayer = layer;
    }

    @Override
    public @Nullable VertexConsumer gtpm$normalLayer() {
        return gtpm$normalLayer == null ? null : gtpm$normalLayer.get();
    }

    @Override
    public void gtpm$surface(int material) {
        if (format != DefaultVertexFormat.BLOCK) return;
        if (gtpm$surfaces == null) gtpm$surfaces = new ByteArrayList();
        // 按实际顶点号定位，包含其他模组和流体直接写入的面。
        gtpm$surfaces.size(vertices / 4);
        gtpm$surfaces.add((byte) material);
    }

    @ModifyReturnValue(method = "build", at = @At("RETURN"))
    private @Nullable MeshData gtpm$writeSurfaces(@Nullable MeshData mesh) {
        if (mesh == null || gtpm$surfaces == null) return mesh;
        var data = mesh.vertexBuffer();
        int padding = format.getOffset(VertexFormatElement.NORMAL) + 3;
        int stride = format.getVertexSize();
        for (int v = 0; v < mesh.drawState().vertexCount(); v++) {
            int quad = v / 4;
            data.put(v * stride + padding, quad < gtpm$surfaces.size() ? gtpm$surfaces.getByte(quad) : (byte) 0);
        }
        gtpm$surfaces = null;
        return mesh;
    }
}
