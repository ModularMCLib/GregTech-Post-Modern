package com.modularmc.gtpm.integration.iris;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.renderer.normal.NormalTexture;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pbr.texture.PBRAtlasTexture;
import net.irisshaders.iris.pbr.texture.PBRTextureManager;
import net.irisshaders.iris.pbr.texture.PBRType;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import static org.lwjgl.opengl.GL11C.*;

/**
 * Iris 的地形程序直接采样方块图集。只在它持有对应派生法线期间替换上传用的 mip 链，
 * 保留原始图像和动画时钟。所有操作由 Iris 加载器及客户端渲染线程串行调用。
 */
@NullMarked
public final class IrisAlbedo {

    private record Sheet(int width, int height, int[] pixels) {

        private NativeImage[] mipmaps(int levels) {
            var image = new NativeImage(width, height, false);
            try {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) image.setPixelRGBA(x, y, pixels[y * width + x]);
                }
                return MipmapGenerator.generateMipLevels(new NativeImage[] { image }, levels);
            } catch (RuntimeException | Error error) {
                image.close();
                throw error;
            }
        }
    }

    private record Replacement(TextureAtlasSprite sprite, NativeImage[] original, NativeImage[] corrected) {

        private void restore(boolean upload) {
            try {
                if (sprite.contents().byMipLevel != corrected) return;
                sprite.contents().byMipLevel = original;
                if (upload) refresh(sprite);
            } catch (IllegalStateException | IllegalArgumentException error) {
                GTPM.LOGGER.warn("Could not restore block albedo for {}", sprite.contents().name(), error);
            } finally {
                for (var image : corrected) image.close();
            }
        }
    }

    private static final Object2ObjectOpenHashMap<ResourceLocation, Sheet> sheets = new Object2ObjectOpenHashMap<>();
    private static final ObjectArrayList<Replacement> applied = new ObjectArrayList<>();
    private static @Nullable PBRAtlasTexture active;

    private IrisAlbedo() {}

    /** 只保留实际派生过法线的底色。法线图集成功上传前不能修改原图集。 */
    public static void prepare(ResourceLocation sprite, int width, int height, int[] pixels) {
        sheets.put(sprite, new Sheet(width, height, pixels));
    }

    /** 在帧边界成批切换。读取已有的 PBR 绑定，不主动要求光影包加载额外图集。 */
    public static void update(Minecraft client, boolean enabled) {
        if (sheets.isEmpty() || !enabled && active == null) return;
        var blocks = client.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        // 光影切换可复用上一包的图集。当前管线实际绑定过 PBR 纹理后才启用。
        var pipeline = enabled ? Iris.getPipelineManager().getPipelineNullable() : null;
        boolean bound = pipeline instanceof IrisRenderingPipeline iris && iris.getCurrentNormalTexture() > 0;
        var normals = bound ? PBRTextureManager.INSTANCE.getHolder(blocks.getId()).normalTexture() : null;
        var target = normals instanceof PBRAtlasTexture atlas ? atlas : null;
        if (target == active) return;
        NormalTexture.upload(blocks.getId(), () -> switchAtlas(blocks, target));
        active = target;
    }

    private static void switchAtlas(TextureAtlas blocks, @Nullable PBRAtlasTexture target) {
        // NativeImage.upload 会更改整张纹理的过滤方式，仅在切换时保存一次。
        int min = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
        int mag = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER);
        try {
            restore(true);
            if (target == null) return;
            for (var entry : sheets.object2ObjectEntrySet()) {
                var name = entry.getKey();
                var normal = target.getSprite(name.withSuffix(PBRType.NORMAL.getSuffix()));
                if (normal == null || normal.getBaseSprite() != blocks.getTextures().get(name)) continue;
                apply(normal.getBaseSprite(), entry.getValue());
            }
        } finally {
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, min);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, mag);
        }
    }

    private static void apply(TextureAtlasSprite sprite, Sheet sheet) {
        var contents = sprite.contents();
        var original = contents.byMipLevel;
        if (original == null || original.length == 0 || original[0] == null ||
                original[0].getWidth() != sheet.width || original[0].getHeight() != sheet.height)
            return;
        try {
            // 已被优化模组释放的底图不能安全还原，保留原有绘制。
            for (var level : original) {
                if (level == null) return;
                level.getPixelRGBA(0, 0);
            }
            var corrected = sheet.mipmaps(original.length - 1);
            var replacement = new Replacement(sprite, original, corrected);
            contents.byMipLevel = corrected;
            try {
                refresh(sprite);
                applied.add(replacement);
            } catch (RuntimeException | Error error) {
                replacement.restore(true);
                throw error;
            }
        } catch (IllegalStateException | IllegalArgumentException error) {
            GTPM.LOGGER.warn("Could not switch Iris albedo for {}", contents.name(), error);
        }
    }

    private static void refresh(TextureAtlasSprite sprite) {
        // 动画和插值器在下一帧直接读取新链，不能在切换光影时倒回第一帧。
        if (sprite.contents().getUniqueFrames().limit(2).count() <= 1) sprite.uploadFirstFrame();
    }

    private static void restore(boolean upload) {
        for (var replacement : applied) replacement.restore(upload);
        applied.clear();
        active = null;
    }

    /** 原版释放图集前交还原始 mip 链，避免双重释放，也不在即将销毁的纹理上重新上传。 */
    public static void clear() {
        restore(false);
        sheets.clear();
    }
}
