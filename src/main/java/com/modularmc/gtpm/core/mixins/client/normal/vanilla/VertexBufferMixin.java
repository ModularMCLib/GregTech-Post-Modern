package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.normal.NormalMesh;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@NullMarked
@Mixin(VertexBuffer.class)
public abstract class VertexBufferMixin implements NormalMesh.Owner {

    @Shadow
    public abstract boolean isInvalid();

    @Unique
    private @Nullable NormalMesh gtpm$mesh;

    @Override
    public void gtpm$attachNormals(boolean sorted) {
        gtpm$mesh = new NormalMesh(sorted);
    }

    @Override
    public @Nullable NormalMesh gtpm$normalMesh() {
        return gtpm$mesh;
    }

    @WrapMethod(method = "upload")
    private void gtpm$upload(MeshData data, Operation<Void> original) {
        var mesh = gtpm$mesh;
        boolean marked = mesh != null && mesh.prepare(data);
        original.call(data);
        if (mesh != null && !isInvalid()) mesh.bind(marked);
    }
}
