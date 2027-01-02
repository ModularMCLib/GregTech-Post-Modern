package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;

import com.modularmc.mmclutils.client.texture.TextureMetadata;

import net.minecraft.Util;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.IntBuffer;
import java.util.concurrent.CompletableFuture;

import static org.lwjgl.opengl.GL12C.*;

/** 法线与可选高光图共用动画时钟，重新可见时直接定位当前帧。 */
@NullMarked
public final class NormalSprite {

    private record Frame(int offset, long end) {}

    public record Preparation(TextureAtlasSprite sprite, int pixels, CompletableFuture<NormalSprite> result) {}

    private record Sheet(int width, int height, int @Nullable [] pixels) {}

    private record Source(ResourceLocation id, int x, int y, FrameSize size, AnimationMetadataSection animation) {}

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final int stride;
    private final int[] normals;
    private final int @Nullable [] specular;
    private final ObjectArrayList<Frame> sequence = new ObjectArrayList<>();
    private final boolean interpolate;
    private long duration;
    private int offset = -1;
    private int next;
    private int mix;

    /** 只在渲染线程复制原图。后台任务不引用图集、精灵或可被重载关闭的原生图像。 */
    public static Preparation prepare(TextureAtlasSprite sprite, ResourceManager resources) {
        var contents = sprite.contents();
        var source = new Source(contents.name(), sprite.getX(), sprite.getY(),
                new FrameSize(contents.width(), contents.height()),
                contents.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                        .orElse(AnimationMetadataSection.EMPTY));
        var base = snapshot(contents);
        var result = CompletableFuture.supplyAsync(() -> {
            try {
                return load(source, base, resources);
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }, Util.backgroundExecutor());
        return new Preparation(sprite, base.width * base.height, result);
    }

    private static Sheet snapshot(SpriteContents contents) {
        int width = contents.width(), height = contents.height();
        try {
            // 有些优化模组在上传后会直接清除原图引用，另一些则只释放像素内存。
            var image = contents.getOriginalImage();
            if (image != null) {
                width = image.getWidth();
                height = image.getHeight();
                return new Sheet(width, height, image.getPixelsRGBA());
            }
        } catch (IllegalStateException | IllegalArgumentException error) {
            GTPM.LOGGER.debug("Reopening released block image {}", contents.name(), error);
        }
        return new Sheet(width, height, null);
    }

    private static NormalSprite load(Source source, Sheet base, ResourceManager resources) throws IOException {
        var id = source.id;
        var manualNormal = resources.getResource(TextureMetadata.textureFile(id.withSuffix("_n")));
        var size = source.size;
        var animation = source.animation;
        int w = base.width, h = base.height;
        int[] normals;
        if (manualNormal.isPresent()) {
            var resource = manualNormal.get();
            try (var stream = resource.open(); var image = NativeImage.read(stream)) {
                var metadata = resource.metadata().getSection(AnimationMetadataSection.SERIALIZER);
                if (metadata.isPresent()) {
                    animation = metadata.get();
                    var frame = animation.calculateFrameSize(image.getWidth(), image.getHeight());
                    if (frame.width() <= 0 || frame.height() <= 0 || image.getWidth() % frame.width() != 0 ||
                            image.getHeight() % frame.height() != 0) {
                        throw new IOException("Invalid normal animation frame size for " + id);
                    }
                    w = Math.multiplyExact(size.width(), image.getWidth() / frame.width());
                    h = Math.multiplyExact(size.height(), image.getHeight() / frame.height());
                } else if ((long) image.getWidth() * h != (long) image.getHeight() * w) {
                    // 没有独立动画描述时，等比例图沿用漫反射时序，单帧手工图固定显示。
                    w = size.width();
                    h = size.height();
                    animation = AnimationMetadataSection.EMPTY;
                }
                normals = resize(image, w, h);
            }
        } else {
            var file = TextureMetadata.textureFile(id);
            if (base.pixels != null) {
                normals = base.pixels;
            } else {
                var diffuse = resources.getResource(file);
                try (var stream = diffuse.orElseThrow(() -> new IOException("Missing block texture " + file)).open();
                        var image = NativeImage.read(stream)) {
                    w = image.getWidth();
                    h = image.getHeight();
                    normals = image.getPixelsRGBA();
                }
            }
        }

        int[] specular = loadSpecular(resources, id, w, h, size);
        var albedo = manualNormal.isPresent() ? null : NormalMap.separateAlbedo(id, normals, w, h, size, specular);
        if (manualNormal.isEmpty()) NormalMap.generateNormal(id, normals, w, h, size, specular);
        if (albedo != null) NormalMap.generateNormal(id, albedo.pixels(), w, h, size, specular);
        specular = packSurface(normals, specular, albedo);
        NormalMap.boundHeight(id, normals, w, h, size, false);
        return new NormalSprite(source, normals, specular, w, h, animation);
    }

    /**
     * 仅内置图集复用第二平面。混合图保留 RG，B 为增益（零表示未校正），A 为零。没有高光图时保留原法线，
     * 第二平面改存金属法线、AO 和增益。副色蒙版复用第二套 AO 的位置，第一平面的 A 始终保留高度。
     */
    private static int @Nullable [] packSurface(int[] normals, int @Nullable [] specular,
                                                MetalAlbedo.@Nullable Correction albedo) {
        if (specular != null) {
            for (int i = 0; i < specular.length; i++) {
                int pixel = specular[i];
                if (albedo != null && MetalAlbedo.nonEmissiveMetal(pixel)) normals[i] = albedo.pixels()[i];
                int gain = albedo == null || pixel >>> 24 != 255 ? 0 : albedo.gain()[i] & 255;
                specular[i] = pixel & 0xffff | gain << 16;
            }
            return specular;
        }
        if (albedo == null) return null;
        int[] metal = albedo.pixels();
        boolean tint = false;
        for (byte shift : albedo.tintShift()) {
            if (shift != 0) {
                tint = true;
                break;
            }
        }
        for (int i = 0; i < metal.length; i++) {
            normals[i] = normals[i] & 0xffffff | metal[i] & 0xff000000;
            // 增益 80..192 无损平移到 1..113。高位在整张精灵内一致，生成 mip 时不会混淆布局。
            int gain = (albedo.gain()[i] & 255) - 79;
            int blue = tint ? 128 + albedo.tintShift()[i] : metal[i] >>> 16 & 255;
            metal[i] = metal[i] & 0xffff | blue << 16 | (tint ? gain | 128 : gain) << 24;
        }
        return metal;
    }

    /** 两套渲染器共用帧布局。单帧掩码在每帧重复，不能把一帧拉伸到整条动画上。 */
    public static int @Nullable [] loadSpecular(ResourceManager resources, ResourceLocation id, int width, int height,
                                                FrameSize frame) {
        var file = TextureMetadata.textureFile(id.withSuffix("_s"));
        var specular = resources.getResource(file);
        if (specular.isEmpty()) return null;
        var resource = specular.get();
        try (var stream = resource.open(); var image = NativeImage.read(stream)) {
            int w = image.getWidth(), h = image.getHeight();
            var timing = resource.metadata().getSection(AnimationMetadataSection.SERIALIZER);
            if (timing.isEmpty() && (long) w * height == (long) h * width) return resize(image, width, height);
            var size = timing.orElse(AnimationMetadataSection.EMPTY).calculateFrameSize(w, h);
            if (size.width() <= 0 || size.height() <= 0 || w % size.width() != 0 || h % size.height() != 0) {
                throw new IOException("Invalid specular frame size for " + file);
            }
            int columns = w / size.width(), rows = h / size.height();
            int targets = width / frame.width() * (height / frame.height());
            if (columns * rows != 1 && columns * rows != targets) {
                throw new IOException("Specular frame count does not match " + id);
            }
            if (columns * frame.width() == width && rows * frame.height() == height) {
                return resize(image, width, height);
            }
            int[] data = new int[Math.multiplyExact(width, height)];
            for (int index = 0; index < targets; index++) {
                int x = index % (width / frame.width()) * frame.width();
                int y = index / (width / frame.width()) * frame.height();
                int sx = index % columns * size.width(), sy = index / columns % rows * size.height();
                for (int dy = 0; dy < frame.height(); dy++) {
                    for (int dx = 0; dx < frame.width(); dx++) {
                        data[(y + dy) * width + x + dx] = image.getPixelRGBA(sx + dx * size.width() / frame.width(),
                                sy + dy * size.height() / frame.height());
                    }
                }
            }
            return data;
        } catch (IOException error) {
            GTPM.LOGGER.warn("Ignoring invalid LabPBR specular texture {}", file, error);
            return null;
        }
    }

    private static int[] resize(NativeImage image, int width, int height) {
        if (image.getWidth() == width && image.getHeight() == height) return image.getPixelsRGBA();
        int[] result = new int[Math.multiplyExact(width, height)];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                result[y * width + x] = image.getPixelRGBA(x * image.getWidth() / width,
                        y * image.getHeight() / height);
            }
        }
        return result;
    }

    private NormalSprite(Source source, int[] normals, int @Nullable [] specular, int w, int h,
                         AnimationMetadataSection animation) {
        x = source.x;
        y = source.y;
        width = source.size.width();
        height = source.size.height();
        stride = w;
        this.normals = normals;
        this.specular = specular;
        if (w == width && h == height) {
            interpolate = false;
            return;
        }
        if (w % width != 0 || h % height != 0) throw new IllegalArgumentException("Invalid sheet for " + source.id);
        int columns = w / width;
        int count = columns * (h / height);
        animation.forEachFrame((index, time) -> {
            if (index >= 0 && index < count && time > 0) addFrame(index, time, columns);
        });
        if (sequence.isEmpty()) {
            for (int i = 0; i < count; i++) addFrame(i, animation.getDefaultFrameTime(), columns);
        }
        interpolate = animation.isInterpolatedFrames() && animated();
    }

    private void addFrame(int index, int time, int columns) {
        if (time <= 0) throw new IllegalArgumentException("Invalid normal animation frame duration");
        duration += time;
        sequence.add(new Frame(index / columns * height * stride + index % columns * width, duration));
    }

    public int pixelCount() {
        return width * height;
    }

    public boolean animated() {
        return sequence.size() > 1;
    }

    /** 只在当前帧或插值权重实际变化时请求上传。单帧动画也可能指定非零起始帧。 */
    public boolean select(long ticks) {
        if (sequence.isEmpty()) {
            offset = 0;
            return true;
        }
        long time = ticks % duration;
        int low = 0, high = sequence.size() - 1;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (time < sequence.get(mid).end) high = mid;
            else low = mid + 1;
        }
        var frame = sequence.get(low);
        long start = low == 0 ? 0 : sequence.get(low - 1).end;
        int weight = interpolate ? (int) (256 * (time - start) / (frame.end - start)) : 0;
        int following = weight == 0 ? frame.offset : sequence.get((low + 1) % sequence.size()).offset;
        if (offset == frame.offset && next == following && mix == weight) return false;
        offset = frame.offset;
        next = following;
        mix = weight;
        return true;
    }

    /** 缓冲区从零开始，容量至少为单帧像素数。每级上传完成后覆盖前一级，无需保存整套 mip。 */
    public void write(IntBuffer buffer, int levels, int specularX, int specularY) {
        writePlane(buffer, levels, normals, x, y);
        if (specular != null) writePlane(buffer, levels, specular, x + specularX, y + specularY);
    }

    private void writePlane(IntBuffer buffer, int levels, int[] data, int left, int top) {
        if (mix == 0 && stride == width) {
            buffer.put(0, data, offset, pixelCount());
        } else {
            for (int row = 0; row < height; row++) {
                int pos = row * stride;
                if (mix == 0) {
                    buffer.put(row * width, data, offset + pos, width);
                    continue;
                }
                for (int col = 0; col < width; col++) {
                    int a = data[offset + pos + col], b = data[next + pos + col];
                    buffer.put(row * width + col, blend(a, b, mix) | blend(a >>> 8, b >>> 8, mix) << 8);
                }
            }
        }
        for (int level = 0; level <= levels; level++) {
            int w = width >> level, h = height >> level;
            if (level > 0) downsample(buffer, w, h, width >> (level - 1));
            glTexSubImage2D(GL_TEXTURE_2D, level, left >> level, top >> level, w, h,
                    GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
        }
    }

    private static void downsample(IntBuffer buffer, int width, int height, int stride) {
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int p = 2 * (row * stride + col);
                int top = average(buffer.get(p), buffer.get(p + 1));
                int bottom = average(buffer.get(p + stride), buffer.get(p + stride + 1));
                buffer.put(row * width + col, average(top, bottom));
            }
        }
    }

    private static int average(int a, int b) {
        return (a & b) + (((a ^ b) & 0xfefefefe) >>> 1);
    }

    private static int blend(int a, int b, int mix) {
        return ((a & 0xff00ff) * (256 - mix) + (b & 0xff00ff) * mix) >>> 8 & 0xff00ff;
    }
}
