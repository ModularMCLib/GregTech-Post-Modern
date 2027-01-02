package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.client.util.ModelEventHelper;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.iris.IrisAlbedo;

import com.modularmc.mmclutils.client.texture.TextureMetadata;

import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.NullMarked;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/** 方块图集和光影加载器共用的材质范围与标准 LabPBR 派生规则。精灵名不含 textures/ 和扩展名。 */
@NullMarked
public final class BlockNormals {

    private static final Set<String> ADDONS = Set.copyOf(AddonFinder.getAddons().keySet());

    private BlockNormals() {}

    /** 同一模型的底图与共面发光覆层必须写入同一地形批次，保留模型的绘制顺序。 */
    public static boolean accepts(ResourceLocation sprite) {
        return NormalMap.accepts(sprite.getNamespace(), sprite.getPath(), ADDONS);
    }

    /** 发光层在法线图集里保留清空值，着色器直接输出原色。 */
    public static boolean needsNormals(ResourceLocation sprite) {
        return accepts(sprite) && !NormalMap.emissive(sprite.getPath());
    }

    private static boolean supplyToIris(ResourceLocation sprite) {
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        return options.enableNormals && options.provideToIris && needsNormals(sprite);
    }

    /** 缺少手工法线时从原始精灵派生，沿用底图动画时序。 */
    public static Optional<Resource> missingNormal(ResourceManager resources, ResourceLocation sprite) {
        if (!supplyToIris(sprite)) return Optional.empty();
        return resources.getResource(TextureMetadata.textureFile(sprite))
                .map(base -> new Resource(base.source(), () -> encodeNormal(resources, base, sprite),
                        base::metadata));
    }

    /** Iris 没有方块上下文，只为明确声明了固定表面的纹理提供内存高光图。 */
    public static Optional<Resource> missingSpecular(ResourceManager resources, ResourceLocation sprite) {
        if (!supplyToIris(sprite)) return Optional.empty();
        var surface = ModelEventHelper.textureSurface(sprite);
        if (surface == null) return Optional.empty();
        return resources.getResource(TextureMetadata.textureFile(sprite))
                .map(base -> new Resource(base.source(), () -> encodeSpecular(base, surface.labPbrSpecular()),
                        base::metadata));
    }

    private static ByteArrayInputStream encodeNormal(ResourceManager resources, Resource base,
                                                     ResourceLocation sprite) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            var animation = base.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                    .orElse(AnimationMetadataSection.EMPTY);
            int w = image.getWidth(), h = image.getHeight();
            var frame = animation.calculateFrameSize(w, h);
            int[] normals = image.getPixelsRGBA();
            int[] specular = NormalSprite.loadSpecular(resources, sprite, w, h, frame);
            var albedo = NormalMap.separateAlbedo(sprite, normals, w, h, frame, specular);
            if (albedo == null || specular != null) NormalMap.generateNormal(sprite, normals, w, h, frame, specular);
            if (albedo != null) {
                int[] metal = albedo.pixels().clone();
                NormalMap.generateNormal(sprite, metal, w, h, frame, specular);
                if (specular == null) {
                    normals = metal;
                } else {
                    for (int i = 0; i < normals.length; i++) {
                        if (MetalAlbedo.nonEmissiveMetal(specular[i])) normals[i] = metal[i];
                    }
                }
            }
            NormalMap.boundHeight(sprite, normals, w, h, frame, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, normals[y * w + x]);
            }
            var encoded = image.asByteArray();
            if (albedo != null) IrisAlbedo.prepare(sprite, w, h, albedo.pixels());
            return new ByteArrayInputStream(encoded);
        }
    }

    private static ByteArrayInputStream encodeSpecular(Resource base, int pixel) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            image.fillRect(0, 0, image.getWidth(), image.getHeight(), pixel);
            return new ByteArrayInputStream(image.asByteArray());
        }
    }
}
