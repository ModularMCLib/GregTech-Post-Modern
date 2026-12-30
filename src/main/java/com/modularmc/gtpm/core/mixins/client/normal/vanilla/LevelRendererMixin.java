package com.modularmc.gtpm.core.mixins.client.normal.vanilla;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.opengl.GL13C.*;

@NullMarked
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Shadow
    protected abstract void renderSectionLayer(RenderType layer, double x, double y, double z,
                                               Matrix4f view, Matrix4f projection);

    @Inject(method = "renderSectionLayer", at = @At("RETURN"))
    private void gtpm$renderNormals(RenderType layer, double x, double y, double z, Matrix4f view,
                                    Matrix4f projection, CallbackInfo ci) {
        if (NormalAtlas.texture() == 0) return;
        var normal = GTRenderTypes.normalLayer(layer);
        if (normal == null) return;
        int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        RenderSystem.activeTexture(GL_TEXTURE2);
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        RenderSystem.activeTexture(unit);
        try {
            renderSectionLayer(normal, x, y, z, view, projection);
        } finally {
            RenderSystem.activeTexture(GL_TEXTURE2);
            RenderSystem.bindTexture(previous);
            RenderSystem.activeTexture(unit);
        }
    }
}
