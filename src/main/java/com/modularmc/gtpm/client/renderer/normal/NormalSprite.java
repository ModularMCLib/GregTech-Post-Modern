package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.server.packs.resources.ResourceManager;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

import static org.lwjgl.opengl.GL12C.*;

/** 静态精灵上传即释放，动画精灵保留各帧的线性 mip 数据，时钟跟随方块图集。 */
@NullMarked
public final class NormalSprite {

    private record Frame(int index, int duration) {}

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final int[][][] frames;
    private final ObjectArrayList<Frame> sequence = new ObjectArrayList<>();
    private final boolean interpolate;
    private final int[] blended;
    private long duration;
    private int cursor;
    private long elapsed;

    public static @Nullable NormalSprite load(TextureAtlasSprite sprite, ResourceManager resources,
                                              int levels) throws IOException {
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
            if (NormalMap.skip(id.getPath())) return null;
            pixels = BlockNormals.generate(id.getPath(), base, size.width(), size.height());
        }
        return new NormalSprite(sprite, pixels, w, h, levels, animation);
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

    private NormalSprite(TextureAtlasSprite sprite, int[] pixels, int w, int h, int levels,
                         AnimationMetadataSection animation) {
        x = sprite.getX();
        y = sprite.getY();
        width = sprite.contents().width();
        height = sprite.contents().height();
        // 单帧图不需要复制整幅像素，也不必构造逐帧索引。
        if (w == width && h == height) {
            frames = new int[][][] { mipmaps(pixels, levels) };
            interpolate = false;
            blended = new int[0];
            return;
        }
        int columns = w / width;
        frames = new int[columns * (h / height)][][];
        for (int i = 0; i < frames.length; i++) {
            int[] frame = new int[width * height];
            int origin = i / columns * height * w + i % columns * width;
            for (int row = 0; row < height; row++) {
                System.arraycopy(pixels, origin + row * w, frame, row * width, width);
            }
            frames[i] = mipmaps(frame, levels);
        }
        animation.forEachFrame((index, time) -> {
            if (index >= 0 && index < frames.length && time > 0) sequence.add(new Frame(index, time));
        });
        if (sequence.isEmpty()) {
            for (int i = 0; i < frames.length; i++) sequence.add(new Frame(i, animation.getDefaultFrameTime()));
        }
        for (var frame : sequence) duration += frame.duration;
        interpolate = animation.isInterpolatedFrames() && sequence.size() > 1;
        blended = interpolate ? new int[width * height] : new int[0];
    }

    /** 法线和高度是线性数据，不能沿用漫反射的伽马校正与透明度剔除。 */
    private int[][] mipmaps(int[] frame, int levels) {
        int[][] result = new int[levels + 1][];
        result[0] = frame;
        for (int level = 1; level <= levels; level++) {
            int w = width >> level, h = height >> level;
            int[] previous = result[level - 1];
            int[] next = new int[w * h];
            int stride = width >> (level - 1);
            for (int row = 0; row < h; row++) {
                for (int col = 0; col < w; col++) {
                    int p = 2 * (row * stride + col);
                    next[row * w + col] = average(average(previous[p], previous[p + 1]),
                            average(previous[p + stride], previous[p + stride + 1]));
                }
            }
            result[level] = next;
        }
        return result;
    }

    private static int average(int a, int b) {
        return (a & b) + (((a ^ b) & 0xfefefefe) >>> 1);
    }

    /** 重建图集时按已流逝的动画刻定位，避免切换光影后动画从头播放。 */
    public boolean upload(long ticks) {
        if (frames.length == 1) {
            write(frames[0], 0);
            return false;
        }
        elapsed = ticks % duration;
        while (elapsed >= sequence.get(cursor).duration) advance();
        write();
        return sequence.size() > 1;
    }

    public void tick() {
        if (++elapsed >= sequence.get(cursor).duration) advance();
        else if (!interpolate) return;
        write();
    }

    private void advance() {
        elapsed -= sequence.get(cursor).duration;
        cursor = (cursor + 1) % sequence.size();
    }

    private void write() {
        var current = sequence.get(cursor);
        int mix = interpolate ? (int) (256L * elapsed / current.duration) : 0;
        write(frames[current.index], mix);
    }

    private void write(int[][] data, int mix) {
        for (int level = 0; level < data.length; level++) {
            int[] pixels = data[level];
            if (mix > 0) {
                int[] next = frames[sequence.get((cursor + 1) % sequence.size()).index][level];
                for (int i = 0; i < pixels.length; i++) {
                    int a = pixels[i], b = next[i];
                    blended[i] = blend(a, b, mix) | blend(a >>> 8, b >>> 8, mix) << 8;
                }
                pixels = blended;
            }
            glTexSubImage2D(GL_TEXTURE_2D, level, x >> level, y >> level, width >> level, height >> level,
                    GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        }
    }

    private static int blend(int a, int b, int mix) {
        return ((a & 0xff00ff) * (256 - mix) + (b & 0xff00ff) * mix) >>> 8 & 0xff00ff;
    }
}
