package com.modularmc.gtpm.client.util;

import com.modularmc.gtpm.client.model.ctm.GTTextureMetadata;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.mmclutils.api.data.TriState;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.blaze3d.vertex.QuadInstance;
import lombok.experimental.UtilityClass;

@UtilityClass
public class TextureMetadataHelper {

    /** 26.1 的模型直接声明整张面的发光等级，合并环境光前逐顶点比较。 */
    public static boolean hasBloom(TextureAtlasSprite sprite, BlockState state, int emission, QuadInstance ambient) {
        var override = bloom(sprite, state);
        if (override != TriState.DEFAULT) return override == TriState.TRUE;
        if (emission == 0) return false;
        int light = LightCoordsUtil.pack(emission, emission);
        for (int i = 0; i < 4; i++) {
            if (isEmissive(light, ambient.getLightCoords(i))) return true;
        }
        return false;
    }

    /** 按模型原有的顶点顺序比较两组光照，不能把混入的环境光当作自发光。 */
    public static boolean hasBloom(TextureAtlasSprite sprite, BlockState state, int[] ambient,
                                   int first, int second, int third, int fourth) {
        var override = bloom(sprite, state);
        if (override != TriState.DEFAULT) return override == TriState.TRUE;
        return isEmissive(first, ambient[0]) || isEmissive(second, ambient[1]) ||
                isEmissive(third, ambient[2]) || isEmissive(fourth, ambient[3]);
    }

    private static TriState bloom(TextureAtlasSprite sprite, BlockState state) {
        var override = sprite.contents().getAdditionalMetadata(GTTextureMetadata.SERIALIZER)
                .orElse(GTTextureMetadata.EMPTY).bloom();
        if (override != TriState.DEFAULT) return override;
        if (!GTPMConfigHolder.INSTANCE.client.bloom.emissiveTexturesHaveBloom) return TriState.FALSE;
        // 不带泛光的灯也用满亮面显示点亮状态，不能从这个满亮面重新推断出泛光。
        if (state.getBlock() instanceof LampBlock && !LampBlock.isBloomEnabled(state)) return TriState.FALSE;
        return TriState.DEFAULT;
    }

    private static boolean isEmissive(int baked, int ambient) {
        // 满亮取自合并前的模型数据，即使白天环境的两个通道都已满，也要保留显式自发光。
        return baked == LightCoordsUtil.FULL_BRIGHT || LightCoordsUtil.block(baked) > LightCoordsUtil.block(ambient) ||
                LightCoordsUtil.sky(baked) > LightCoordsUtil.sky(ambient);
    }
}
