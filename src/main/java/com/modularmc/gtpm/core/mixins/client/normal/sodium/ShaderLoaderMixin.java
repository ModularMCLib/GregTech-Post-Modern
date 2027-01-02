package com.modularmc.gtpm.core.mixins.client.normal.sodium;

import com.modularmc.gtpm.GTPM;

import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
import net.minecraft.resources.Identifier;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ShaderLoader.class, remap = false)
public abstract class ShaderLoaderMixin {

    // NeoForge 按模块查找资源，主着色器和 #import 都要从资源所属的模块读取。
    @ModifyReceiver(method = "getShaderSource",
                    at = @At(value = "INVOKE",
                             target = "Ljava/lang/Class;getResourceAsStream(Ljava/lang/String;)Ljava/io/InputStream;"))
    private static Class<?> gtpm$shaderOwner(Class<?> owner, String path, @Local(argsOnly = true) Identifier shader) {
        return GTPM.MOD_ID.equals(shader.getNamespace()) ? GTPM.class : owner;
    }
}
