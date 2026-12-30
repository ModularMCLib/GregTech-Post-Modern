package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.server.packs.resources.ResourceManager;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;

import java.io.IOException;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL12C.*;

/** 只保留原尺寸法线像素。动画按图集时钟直接定位，跳过不可见期间的中间帧。 */
@NullMarked
public final class NormalSprite {

    private record Frame(int offset, long end) {}

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final int stride;
    private final int[] pixels;
    private final ObjectArrayList<Frame> sequence = new ObjectArrayList<>();
    private final boolean interpolate;
    private long duration;
    private int offset = -1;
    private int next;
    private int mix;

    public static NormalSprite load(TextureAtlasSprite sprite, ResourceManager resources) throws IOException {
        var contents = sprite.contents();
        var id = contents.name();
        var manual = resources.getResource(id.withPath("textures/" + id.getPath() + "_n.png"));
        var base = contents.getOriginalImage();
        int w = base.getWidth(), h = base.getHeight();
        var size = new FrameSize(contents.width(), contents.height());
        var animation = contents.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                .orElse(AnimationMetadataSection.EMPTY);
        int[] pixels;
        if (manual.isPresent()) {
            var resource = manual.get();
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
                pixels = resize(image, w, h);
            }
        } else {
            pixels = BlockNormals.generate(id.getPath(), base, size.width(), size.height());
        }
        return new NormalSprite(sprite, pixels, w, h, animation);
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

    private NormalSprite(TextureAtlasSprite sprite, int[] pixels, int w, int h, AnimationMetadataSection animation) {
        x = sprite.getX();
        y = sprite.getY();
        width = sprite.contents().width();
        height = sprite.contents().height();
        stride = w;
        this.pixels = pixels;
        if (w == width && h == height) {
            interpolate = false;
            return;
        }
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
    public void write(IntBuffer buffer, int levels) {
        if (mix == 0 && stride == width) {
            buffer.put(0, pixels, offset, pixelCount());
        } else {
            for (int row = 0; row < height; row++) {
                int pos = row * stride;
                if (mix == 0) {
                    buffer.put(row * width, pixels, offset + pos, width);
                    continue;
                }
                for (int col = 0; col < width; col++) {
                    int a = pixels[offset + pos + col], b = pixels[next + pos + col];
                    buffer.put(row * width + col, blend(a, b, mix) | blend(a >>> 8, b >>> 8, mix) << 8);
                }
            }
        }
        for (int level = 0; level <= levels; level++) {
            int w = width >> level, h = height >> level;
            if (level > 0) downsample(buffer, w, h, width >> (level - 1));
            glTexSubImage2D(GL_TEXTURE_2D, level, x >> level, y >> level, w, h,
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
