package com.modularmc.gtpm.core.mixins.iris;

import com.modularmc.gtpm.client.renderer.normal.BlockNormals;
import com.modularmc.gtpm.integration.iris.LabPbrEmission;

import net.irisshaders.iris.pbr.loader.AtlasPBRLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** 先走 Iris 原有的资源查找。手工提供的材质始终优先，也不向全局资源管理器注册派生图。 */
@NullMarked
@Mixin(value = AtlasPBRLoader.class, remap = false)
public abstract class AtlasPBRLoaderMixin {

    @WrapOperation(method = "createPBRSprite",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/server/packs/resources/ResourceManager;getResource(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"))
    private Optional<Resource> gtpm$deriveMaterial(ResourceManager resources, ResourceLocation id,
                                                   Operation<Optional<Resource>> original) {
        var resource = original.call(resources, id);
        if (resource.isPresent()) return resource;
        if (id.getPath().endsWith("_n.png")) {
            return BlockNormals.missingNormal(resources, id);
        }
        var emission = LabPbrEmission.derive(resources, id);
        return emission.isPresent() ? emission : BlockNormals.missingSpecular(resources, id);
    }
}
