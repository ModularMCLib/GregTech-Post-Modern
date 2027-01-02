package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.client.util.ModelEventHelper;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.iris.IrisAlbedo;

import com.modularmc.mmclutils.client.texture.TextureMetadata;

import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.stb.STBIWriteCallback;
import org.lwjgl.stb.STBImageWrite;
import org.lwjgl.system.MemoryUtil;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/** 方块图集和光影加载器共用的材质范围与标准 LabPBR 派生规则。精灵名不含 textures/ 和扩展名。 */
@NullMarked
public final class BlockNormals {

    private static final Set<String> ADDONS = Set.copyOf(AddonFinder.getAddons().keySet());

    private BlockNormals() {}

    /** 同一模型的底图与共面发光覆层必须写入同一地形批次，保留模型的绘制顺序。 */
    public static boolean accepts(Identifier sprite) {
        return NormalMap.accepts(sprite.getNamespace(), sprite.getPath(), ADDONS);
    }

    /** 发光层在法线图集里保留清空值，着色器直接输出原色。 */
    public static boolean needsNormals(Identifier sprite) {
        return accepts(sprite) && !NormalMap.emissive(sprite.getPath());
    }

    private static boolean supplyToIris(Identifier sprite) {
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        return options.enableNormals && options.provideToIris && needsNormals(sprite);
    }

    /** 缺少手工法线时从原始精灵派生，沿用底图动画时序。 */
    public static Optional<Resource> missingNormal(ResourceManager resources, Identifier sprite) {
        if (!supplyToIris(sprite)) return Optional.empty();
        return resources.getResource(TextureMetadata.textureFile(sprite))
                .map(base -> new Resource(base.source(), () -> encodeNormal(resources, base, sprite),
                        base::metadata));
    }

    /** Iris 没有方块上下文，只为明确声明了固定表面的纹理提供内存高光图。 */
    public static Optional<Resource> missingSpecular(ResourceManager resources, Identifier sprite) {
        if (!supplyToIris(sprite)) return Optional.empty();
        var surface = ModelEventHelper.textureSurface(sprite);
        if (surface == null) return Optional.empty();
        return resources.getResource(TextureMetadata.textureFile(sprite))
                .map(base -> new Resource(base.source(), () -> encodeSpecular(base, surface.labPbrSpecular()),
                        base::metadata));
    }

    private static ByteArrayInputStream encodeNormal(ResourceManager resources, Resource base,
                                                     Identifier sprite) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            int w = image.getWidth(), h = image.getHeight();
            var frame = base.metadata().getSection(AnimationMetadataSection.TYPE)
                    .map(animation -> animation.calculateFrameSize(w, h)).orElseGet(() -> new FrameSize(w, h));
            int[] normals = image.getPixelsABGR();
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
                for (int x = 0; x < w; x++) image.setPixelABGR(x, y, normals[y * w + x]);
            }
            var encoded = encodePng(image);
            if (albedo != null) IrisAlbedo.prepare(sprite, w, h, albedo.pixels());
            return new ByteArrayInputStream(encoded);
        }
    }

    /** 直接将 RGBA 原生内存编码到资源流，避免生成中间文件。 */
    public static byte[] encodePng(NativeImage image) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var write = STBIWriteCallback.create((context, data, size) -> {
            byte[] bytes = new byte[size];
            MemoryUtil.memByteBuffer(data, size).get(bytes);
            output.writeBytes(bytes);
        })) {
            int stride = image.getWidth() * 4;
            if (!STBImageWrite.stbi_write_png_to_func(write, 0, image.getWidth(), image.getHeight(), 4,
                    MemoryUtil.memByteBuffer(image.getPointer(), stride * image.getHeight()), stride)) {
                throw new IOException("Failed to encode LabPBR texture");
            }
        }
        return output.toByteArray();
    }

    private static ByteArrayInputStream encodeSpecular(Resource base, int pixel) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            image.fillRect(0, 0, image.getWidth(), image.getHeight(), ARGB.fromABGR(pixel));
            return new ByteArrayInputStream(encodePng(image));
        }
    }
}
