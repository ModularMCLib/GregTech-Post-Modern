package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalMesh;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

import com.mojang.blaze3d.vertex.VertexBuffer;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@NullMarked
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin {

    @Shadow
    public abstract VertexBuffer getBuffer(RenderType layer);

    @Inject(method = "<init>", at = @At("RETURN"))
    private void gtpm$attachLayers(CallbackInfo ci) {
        for (var layer : RenderType.chunkBufferLayers()) {
            boolean sorted = layer == RenderType.translucent();
            if ((sorted || layer == GTRenderTypes.NORMAL_SOLID || layer == GTRenderTypes.NORMAL_MIPPED ||
                    layer == GTRenderTypes.NORMAL_CUTOUT) && getBuffer(layer) instanceof NormalMesh.Owner owner) {
                owner.gtpm$attachNormals(sorted);
            }
        }
    }
}
