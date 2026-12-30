package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.minecraft.client.renderer.RenderType;

import com.mojang.blaze3d.systems.RenderSystem;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.opengl.GL13C.*;

@NullMarked
@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {

    @Shadow
    private RenderSectionManager renderSectionManager;

    // Sodium 在 solid 调用中连续绘制实体与镂空层。纹理单元 0 和 1 分别留给方块与光照图。
    @Inject(method = "drawChunkLayer", at = @At("RETURN"))
    private void gtpm$renderNormals(RenderType layer, ChunkRenderMatrices matrices, double x, double y, double z,
                                    CallbackInfo ci) {
        if (layer != RenderType.solid() || NormalAtlas.texture() == 0 || NormalAtlas.shaderPackActive()) return;
        int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        RenderSystem.activeTexture(GL_TEXTURE2);
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        try {
            RenderSystem.bindTexture(NormalAtlas.texture());
            RenderSystem.activeTexture(unit);
            renderSectionManager.renderLayer(matrices, GTSodiumCompat.NORMAL_RENDER_PASS, x, y, z);
        } finally {
            RenderSystem.activeTexture(GL_TEXTURE2);
            RenderSystem.bindTexture(previous);
            RenderSystem.activeTexture(unit);
        }
    }
}
