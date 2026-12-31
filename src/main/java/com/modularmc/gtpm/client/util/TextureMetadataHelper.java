package com.modularmc.gtpm.client.util;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.model.ctm.GTTextureMetadata;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.mmclutils.api.data.TriState;
import com.modularmc.mmclutils.client.texture.TextureMetadata;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import lombok.experimental.UtilityClass;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@UtilityClass
public class TextureMetadataHelper {

    private static final Map<ResourceLocation, Optional<GTTextureMetadata>> metadataCache = new ConcurrentHashMap<>();

    public static Optional<GTTextureMetadata> getMetadata(Material material) {
        return getMetadataFromRelativeLocation(material.texture());
    }

    public static Optional<GTTextureMetadata> getMetadataFromRelativeLocation(ResourceLocation sprite) {
        // 缓存键直接使用图集中的精灵标识，只在首次加载时构造资源文件路径。
        return metadataCache.computeIfAbsent(sprite, id -> {
            try {
                return TextureMetadata.read(Minecraft.getInstance().getResourceManager(),
                        TextureMetadata.textureFile(id),
                        GTTextureMetadata.SERIALIZER);
            } catch (IOException | RuntimeException e) {
                GTPM.LOGGER.error("Error loading texture metadata for {}", id, e);
                return Optional.empty();
            }
        });
    }

    /** 按模型原有的顶点顺序比较两组光照，不能把混入的环境光当作自发光。 */
    public static boolean hasBloom(TextureAtlasSprite sprite, BlockState state, int[] ambient,
                                   int first, int second, int third, int fourth) {
        var override = getMetadataFromRelativeLocation(sprite.contents().name()).orElse(GTTextureMetadata.EMPTY)
                .bloom();
        if (override != TriState.DEFAULT) return override == TriState.TRUE;
        if (!GTPMConfigHolder.INSTANCE.client.bloom.emissiveTexturesHaveBloom) return false;
        // 不带泛光的灯也用满亮面显示点亮状态，不能从这个满亮面重新推断出泛光。
        if (state.getBlock() instanceof LampBlock && !LampBlock.isBloomEnabled(state)) return false;
        return isEmissive(first, ambient[0]) || isEmissive(second, ambient[1]) ||
                isEmissive(third, ambient[2]) || isEmissive(fourth, ambient[3]);
    }

    private static boolean isEmissive(int baked, int ambient) {
        // 满亮取自合并前的模型数据，即使白天环境的两个通道都已满，也要保留显式自发光。
        return baked == LightTexture.FULL_BRIGHT || LightTexture.block(baked) > LightTexture.block(ambient) ||
                LightTexture.sky(baked) > LightTexture.sky(ambient);
    }

    static void invalidateCaches() {
        metadataCache.clear();
    }
}
