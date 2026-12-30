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

/** 方块图集和光影加载器共用的材质范围与派生规则。精灵名不含 textures/ 和扩展名。 */
@NullMarked
public final class BlockNormals {

    private static final Set<String> ADDONS = Set.copyOf(AddonFinder.getAddons().keySet());

    private BlockNormals() {}

    public static boolean accepts(ResourceLocation sprite) {
        return NormalMap.accepts(sprite.getNamespace(), sprite.getPath(), ADDONS);
    }

    public static int[] generate(String path, NativeImage image, int frameWidth, int frameHeight) {
        int[] pixels = image.getPixelsRGBA();
        NormalMap.generate(path, pixels, image.getWidth(), image.getHeight(), frameWidth, frameHeight);
        return pixels;
    }

    /** 仅在原资源查找失败时调用。派生图沿用原图的动画时序，不写入资源包。 */
    public static Optional<Resource> missing(ResourceManager resources, ResourceLocation id) {
        String file = id.getPath();
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        if (!file.startsWith("textures/block/") || !options.enableNormals || !options.provideToIris)
            return Optional.empty();
        var sprite = id.withPath(file.substring("textures/".length(), file.length() - "_n.png".length()));
        if (!accepts(sprite)) return Optional.empty();
        var diffuse = id.withPath("textures/" + sprite.getPath() + ".png");
        return resources.getResource(diffuse)
                .map(base -> new Resource(base.source(), () -> encode(base, sprite.getPath()), base::metadata));
    }

    private static ByteArrayInputStream encode(Resource base, String path) throws IOException {
        try (var stream = base.open(); var image = NativeImage.read(stream)) {
            var animation = base.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                    .orElse(AnimationMetadataSection.EMPTY);
            int w = image.getWidth(), h = image.getHeight();
            var frame = animation.calculateFrameSize(w, h);
            int[] normals = generate(path, image, frame.width(), frame.height());
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, normals[y * w + x]);
            }
            return new ByteArrayInputStream(image.asByteArray());
        }
    }
}
