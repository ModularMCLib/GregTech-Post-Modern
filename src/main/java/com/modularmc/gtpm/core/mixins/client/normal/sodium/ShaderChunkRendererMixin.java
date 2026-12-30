package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.renderer.normal.NormalAtlas;
import com.modularmc.gtpm.client.renderer.normal.NormalLighting;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.opengl.GL20C.*;

@NullMarked
@Mixin(value = ShaderChunkRenderer.class, remap = false)
public abstract class ShaderChunkRendererMixin {

    // 仅用作程序缓存键，不注册新层。透明排序、几何和混合状态仍归 Sodium 原来的透明层。
    @Unique
    private static final TerrainRenderPass gtpm$sortedNormals = new TerrainRenderPass(RenderType.translucent(), true,
            false);

    @Shadow
    protected GlProgram<ChunkShaderInterface> activeProgram;

    @ModifyArg(method = "begin",
               at = @At(value = "INVOKE",
                        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/shader/ChunkShaderOptions;<init>(Lnet/caffeinemc/mods/sodium/client/render/chunk/shader/ChunkFogMode;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexType;)V"))
    private TerrainRenderPass gtpm$shaderPass(TerrainRenderPass pass) {
        return pass == DefaultTerrainRenderPasses.TRANSLUCENT && NormalAtlas.texture() != 0 &&
                !NormalAtlas.shaderPackActive() ? gtpm$sortedNormals : pass;
    }

    // 沿用 Sodium 的程序缓存、属性绑定和销毁路径，不争用 Iris 对 begin 中 compileProgram 的重定向。
    @ModifyArg(method = "createShader",
               index = 1,
               at = @At(value = "INVOKE",
                        target = "Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderLoader;loadShader(Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderType;Lnet/minecraft/resources/ResourceLocation;Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderConstants;)Lnet/caffeinemc/mods/sodium/client/gl/shader/GlShader;"))
    private ResourceLocation gtpm$normalShader(ResourceLocation shader,
                                               @Local(argsOnly = true) ChunkShaderOptions options) {
        if (options.pass() != GTSodiumCompat.NORMAL_RENDER_PASS && options.pass() != gtpm$sortedNormals) return shader;
        return GTPM.id(shader.getPath().endsWith(".vsh") ? "blocks/normal_terrain.vsh" : "blocks/normal_terrain.fsh");
    }

    @Inject(method = "begin", at = @At("RETURN"))
    private void gtpm$setLighting(CallbackInfo ci, @Local ChunkShaderOptions options) {
        if (options.pass() != GTSodiumCompat.NORMAL_RENDER_PASS && options.pass() != gtpm$sortedNormals) return;
        int program = activeProgram.handle();
        var light = NormalLighting.sun();
        glUniform1i(glGetUniformLocation(program, "NormalAtlas"), 2);
        glUniform4f(glGetUniformLocation(program, "SunAndStrength"), light.x(), light.y(), light.z(), light.w());
    }
}
