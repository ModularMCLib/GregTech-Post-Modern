package com.modularmc.gtpm.integration.iris;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.model.ctm.GTTextureMetadata;
import com.modularmc.gtpm.client.renderer.normal.BlockNormals;

import com.modularmc.mmclutils.api.data.TriState;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.NullMarked;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;

/** 仅为 Iris 图集加载器提供缺失的高光图，沿用当前资源包的原图、动画帧和元数据。 */
@NullMarked
public final class LabPbrEmission {

    private LabPbrEmission() {}

    public static Optional<Resource> derive(ResourceManager resources, Identifier specular) {
        String file = specular.getPath();
        if (!specular.getNamespace().equals(GTPM.MOD_ID) || !file.startsWith("textures/block/") ||
                !(file.endsWith("_bloom_s.png") || file.endsWith("_bloom_ctm_s.png"))) {
            return Optional.empty();
        }
        var diffuse = specular.withPath(file.substring(0, file.length() - "_s.png".length()) + ".png");
        return resources.getResource(diffuse)
                .map(base -> new Resource(base.source(), () -> derive(base), base::metadata));
    }

    private static ByteArrayInputStream derive(Resource base) throws IOException {
        boolean enabled = base.metadata().getSection(GTTextureMetadata.SERIALIZER)
                .orElse(GTTextureMetadata.EMPTY).bloom() != TriState.FALSE;
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            for (int y = 0; y < image.getHeight(); ++y) {
                for (int x = 0; x < image.getWidth(); ++x) {
                    int coverage = image.getPixel(x, y) >>> 24;
                    // LabPBR 的 255 为保留值。零覆盖仍为零，其他覆盖率映射到 1 至 254。
                    int emission = enabled ? (coverage * 254 + 127) / 255 : 0;
                    image.setPixel(x, y, emission << 24);
                }
            }
            return new ByteArrayInputStream(BlockNormals.encodePng(image));
        }
    }
}
