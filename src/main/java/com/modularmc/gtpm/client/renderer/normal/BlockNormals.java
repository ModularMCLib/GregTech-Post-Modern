package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.config.GTPMConfigHolder;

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

    /** 仅在原 _n.png 查找失败时调用。派生标准 LabPBR 法线图，沿用原图动画时序。 */
    public static Optional<Resource> missingNormal(ResourceManager resources, ResourceLocation id) {
        String file = id.getPath();
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        if (!file.startsWith("textures/block/") || !file.endsWith("_n.png") ||
                !options.enableNormals || !options.provideToIris) {
            return Optional.empty();
        }
        String path = file.substring("textures/".length(), file.length() - "_n.png".length());
        if (!NormalMap.accepts(id.getNamespace(), path, ADDONS)) return Optional.empty();
        var diffuse = id.withPath("textures/" + path + ".png");
        return resources.getResource(diffuse)
                .map(base -> new Resource(base.source(), () -> encodeNormal(base, path), base::metadata));
    }

    /** 仅在原 _s.png 查找失败时调用。派生标准 LabPBR 高光图（光滑度 + F0/金属度），沿用原图动画时序。 */
    public static Optional<Resource> missingSpecular(ResourceManager resources, ResourceLocation id) {
        String file = id.getPath();
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        if (!file.startsWith("textures/block/") || !file.endsWith("_s.png") ||
                !options.enableNormals || !options.provideToIris) {
            return Optional.empty();
        }
        String path = file.substring("textures/".length(), file.length() - "_s.png".length());
        if (!NormalMap.accepts(id.getNamespace(), path, ADDONS) || NormalMap.emissive(path)) return Optional.empty();
        var diffuse = id.withPath("textures/" + path + ".png");
        return resources.getResource(diffuse)
                .map(base -> new Resource(base.source(), () -> encodeSpecular(base, path), base::metadata));
    }

    private static ByteArrayInputStream encodeNormal(Resource base, String path) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            var animation = base.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                    .orElse(AnimationMetadataSection.EMPTY);
            int w = image.getWidth(), h = image.getHeight();
            var frame = animation.calculateFrameSize(w, h);
            int[] normals = image.getPixelsRGBA();
            NormalMap.generateNormal(path, normals, w, h, frame.width(), frame.height());
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, normals[y * w + x]);
            }
            return new ByteArrayInputStream(image.asByteArray());
        }
    }

    private static ByteArrayInputStream encodeSpecular(Resource base, String path) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            int w = image.getWidth(), h = image.getHeight();
            int[] specular = image.getPixelsRGBA();
            NormalMap.generateSpecular(path, specular);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, specular[y * w + x]);
            }
            return new ByteArrayInputStream(image.asByteArray());
        }
    }
}
