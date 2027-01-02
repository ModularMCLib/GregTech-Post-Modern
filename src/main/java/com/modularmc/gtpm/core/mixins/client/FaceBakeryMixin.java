package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.core.util.extensions.BakedQuadExt;

import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FaceBakery.class)
public abstract class FaceBakeryMixin {

    @ModifyReturnValue(method = "bakeQuad(Lnet/minecraft/client/resources/model/ModelBaker;Lorg/joml/Vector3fc;Lorg/joml/Vector3fc;Lnet/minecraft/client/resources/model/cuboid/CuboidFace;Lnet/minecraft/client/resources/model/sprite/Material$Baked;Lnet/minecraft/core/Direction;Lnet/minecraft/client/renderer/block/dispatch/ModelState;Lnet/minecraft/client/resources/model/cuboid/CuboidRotation;ZI)Lnet/minecraft/client/resources/model/geometry/BakedQuad;",
            at = @At("RETURN"))
    private static BakedQuad gtpm$recordTextureSlot(BakedQuad quad, @Local(argsOnly = true) CuboidFace face) {
        BakedQuadExt.of(quad).gtpm$setTextureKey(face.texture());
        return quad;
    }
}
