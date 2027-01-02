package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;
import com.modularmc.gtpm.client.renderer.normal.NormalMesh;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@NullMarked
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @WrapOperation(method = "renderSectionLayer",
                   at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;draw()V"))
    private void gtpm$drawSorted(VertexBuffer buffer, Operation<Void> original, RenderType layer,
                                 double x, double y, double z, Matrix4f view, Matrix4f projection,
                                 @Local ShaderInstance shader, @Local BlockPos origin) {
        if (layer == RenderType.translucent() && buffer instanceof NormalMesh.Owner owner) {
            var mesh = owner.gtpm$normalMesh();
            if (mesh != null &&
                    mesh.drawNormals(shader, view, projection, origin, x, y, z, () -> original.call(buffer)))
                return;
        }
        original.call(buffer);
    }

    @WrapMethod(method = "renderSectionLayer")
    private void gtpm$renderNormals(RenderType layer, double x, double y, double z, Matrix4f view,
                                    Matrix4f projection, Operation<Void> original) {
        original.call(layer, x, y, z, view, projection);
        var normal = GTRenderTypes.normalLayer(layer);
        if (normal == null || !NormalAtlas.drawLayers()) return;

        // ShaderInstance 清理采样器时会解绑第三个纹理单元，绘制后恢复调用方的绑定。
        int unit = GlStateManager._getActiveTexture();
        int previous = NormalLighting.binding();
        try {
            original.call(normal, x, y, z, view, projection);
        } finally {
            NormalLighting.bind(previous, unit);
        }
    }
}
