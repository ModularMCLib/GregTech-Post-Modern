package com.modularmc.gtpm.integration.iris;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.renderer.normal.AtlasRegion;
import com.modularmc.gtpm.core.mixins.iris.AnimationStateAccessor;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pbr.texture.PBRAtlasTexture;
import net.irisshaders.iris.pbr.texture.PBRTextureManager;
import net.irisshaders.iris.pbr.texture.PBRType;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * Iris 的地形程序直接采样方块图集。只在它持有对应派生法线期间替换上传用的 mip 链，
 * 保留原始图像和动画时钟。所有操作由 Iris 加载器及客户端渲染线程串行调用。
 */
@NullMarked
public final class IrisAlbedo {

    private record Sheet(int width, int height, int[] pixels) {

        private NativeImage[] mipmaps(SpriteContents contents) {
            var image = new NativeImage(width, height, false);
            try {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) image.setPixelABGR(x, y, pixels[y * width + x]);
                }
                return MipmapGenerator.generateMipLevels(contents.name(), new NativeImage[] { image },
                        contents.byMipLevel.length - 1, MipmapStrategy.AUTO, 0.0f, contents.transparency());
            } catch (RuntimeException | Error error) {
                image.close();
                throw error;
            }
        }
    }

    private static final Object2ObjectOpenHashMap<Identifier, Sheet> sheets = new Object2ObjectOpenHashMap<>();
    private static final Reference2ObjectOpenHashMap<TextureAtlasSprite, SpriteContents.AnimationState> animations =
            new Reference2ObjectOpenHashMap<>();
    private static final ObjectArrayList<TextureAtlasSprite> applied = new ObjectArrayList<>();
    private static @Nullable PBRAtlasTexture active;

    private IrisAlbedo() {}

    /** 每次拼接时记录原版已为动画创建的独立帧，在相同纹理上切换底色。 */
    public static void track(TextureAtlasSprite sprite, SpriteContents.AnimationState state) {
        animations.put(sprite, state);
    }

    /** 只保留实际派生过法线的底色。法线图集成功上传前不能修改原图集。 */
    public static void prepare(Identifier sprite, int width, int height, int[] pixels) {
        sheets.put(sprite, new Sheet(width, height, pixels));
    }

    /** 在帧边界成批切换。读取已有的 PBR 绑定，不主动要求光影包加载额外图集。 */
    public static void update(Minecraft client, boolean enabled) {
        if (sheets.isEmpty() || !enabled && active == null) return;
        var blocks = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        // 光影切换可复用上一包的图集。当前管线实际绑定过 PBR 纹理后才启用。
        var pipeline = enabled ? Iris.getPipelineManager().getPipelineNullable() : null;
        boolean bound = pipeline instanceof IrisRenderingPipeline iris && iris.getCurrentNormalTexture() > 0;
        var normals = bound ? PBRTextureManager.INSTANCE.getHolder(((GlTexture) blocks.getTexture()).glId()).normalTexture() : null;
        var target = normals instanceof PBRAtlasTexture atlas ? atlas : null;
        if (target == active) return;
        for (var sprite : applied) upload(blocks, sprite, sprite.contents().byMipLevel);
        applied.clear();
        active = target;
        if (target == null) return;
        for (var entry : sheets.object2ObjectEntrySet()) {
            var name = entry.getKey();
            var normal = target.getSprite(name.withSuffix(PBRType.NORMAL.getSuffix()));
            if (normal == null || normal.getBaseSprite() != blocks.getTextures().get(name)) continue;
            apply(blocks, normal.getBaseSprite(), entry.getValue());
        }
    }

    private static void apply(TextureAtlas blocks, TextureAtlasSprite sprite, Sheet sheet) {
        var contents = sprite.contents();
        var original = contents.byMipLevel;
        if (original == null || original.length == 0 || original[0] == null ||
                original[0].getWidth() != sheet.width || original[0].getHeight() != sheet.height)
            return;
        try {
            // 部分优化模组在拼接后释放像素，无法还原的图不做替换。
            for (var level : original) {
                if (level == null || level.getPointer() == 0) return;
            }
            var corrected = sheet.mipmaps(contents);
            try {
                upload(blocks, sprite, corrected);
                applied.add(sprite);
            } catch (RuntimeException | Error error) {
                upload(blocks, sprite, original);
                throw error;
            } finally {
                for (var image : corrected) image.close();
            }
        } catch (IllegalStateException | IllegalArgumentException error) {
            GTPM.LOGGER.warn("Could not switch Iris albedo for {}", contents.name(), error);
        }
    }

    private static void upload(TextureAtlas blocks, TextureAtlasSprite sprite, NativeImage[] levels) {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        var contents = sprite.contents();
        var animation = animations.get(sprite);
        int w = contents.width(), h = contents.height();
        if (animation == null) {
            var texture = blocks.getTexture();
            var region = AtlasRegion.of(sprite, texture.getWidth(0));
            var scratch = MemoryUtil.memAllocInt(region.uploadPixels());
            try {
                for (int level = 0; level < levels.length; level++) {
                    var image = levels[level];
                    var pixels = MemoryUtil.memIntBuffer(image.getPointer(), image.getWidth() * image.getHeight());
                    region.upload(texture, level, pixels, image.getWidth(), scratch, 0, 0);
                }
            } finally {
                MemoryUtil.memFree(scratch);
            }
        } else {
            int columns = levels[0].getWidth() / w;
            ((AnimationStateAccessor) animation).gtpm$frames().int2ObjectEntrySet().forEach(entry -> {
                int frame = entry.getIntKey();
                int x = frame % columns * w, y = frame / columns * h;
                for (int level = 0; level < levels.length; level++) {
                    encoder.writeToTexture(entry.getValue().texture(), levels[level], level, 0, 0, 0,
                            w >> level, h >> level, x >> level, y >> level);
                }
            });
        }
    }

    /** 原版即将释放图集，丢弃当前帧引用，无需重新上传原始像素。 */
    public static void clear() {
        active = null;
        applied.clear();
        animations.clear();
        sheets.clear();
    }
}
