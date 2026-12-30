package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static org.lwjgl.opengl.GL13C.*;

@NullMarked
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    // 半透明面必须和水、玻璃共用排序索引。仅替换地形程序，保留原来的缓冲、混合和输出目标。
    @ModifyExpressionValue(method = "renderSectionLayer",
                           at = @At(value = "INVOKE",
                                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;getShader()Lnet/minecraft/client/renderer/ShaderInstance;"))
    private ShaderInstance gtpm$sortedNormals(ShaderInstance shader, RenderType layer) {
        if (NormalAtlas.texture() == 0) return shader;
        if (layer == RenderType.translucent() && shader == GameRenderer.getRendertypeTranslucentShader()) {
            return NormalLighting.shader(0, true);
        }
        if (layer == RenderType.tripwire() && shader == GameRenderer.getRendertypeTripwireShader()) {
            return NormalLighting.shader(0.1f, true);
        }
        return shader;
    }

    @WrapMethod(method = "renderSectionLayer")
    private void gtpm$renderNormals(RenderType layer, double x, double y, double z, Matrix4f view,
                                    Matrix4f projection, Operation<Void> original) {
        if (NormalAtlas.texture() == 0) {
            original.call(layer, x, y, z, view, projection);
            return;
        }
        if (layer != RenderType.translucent() && layer != RenderType.tripwire()) {
            original.call(layer, x, y, z, view, projection);
            layer = GTRenderTypes.normalLayer(layer);
            if (layer == null) return;
        }
        int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        RenderSystem.activeTexture(GL_TEXTURE2);
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        RenderSystem.activeTexture(unit);
        try {
            original.call(layer, x, y, z, view, projection);
        } finally {
            RenderSystem.activeTexture(GL_TEXTURE2);
            RenderSystem.bindTexture(previous);
            RenderSystem.activeTexture(unit);
        }
    }
}
