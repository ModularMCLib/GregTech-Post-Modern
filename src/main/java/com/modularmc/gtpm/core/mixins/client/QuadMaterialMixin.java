package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.client.model.ctm.GTTextureMetadata;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 直接使用当前精灵随图集读取的元数据。只有连接纹理触发模型包装，单独发光或固定表面不会触发。 */
@Mixin(BakedQuad.MaterialInfo.class)
public abstract class QuadMaterialMixin {

    @Shadow
    public abstract TextureAtlasSprite sprite();

    @ModifyReturnValue(method = "flags", at = @At("RETURN"))
    private int gtpm$connected(int flags) {
        var metadata = sprite().contents().getAdditionalMetadata(GTTextureMetadata.SERIALIZER);
        return metadata.isPresent() && metadata.get().connectionTexture() != null ?
                flags | CTMBakedModel.CONNECTED : flags;
    }
}
