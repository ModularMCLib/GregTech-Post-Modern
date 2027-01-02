package com.modularmc.gtpm.client.renderer.normal;

import net.minecraft.client.resources.metadata.animation.FrameSize;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/** 从未染色的金属底图分离手绘反光。一个实例只处理一张精灵，工作区在动画帧和 CTM 子图间复用。 */
@NullMarked
public final class MetalAlbedo {

    /** 增益以 128 为中性值，染色权重记录有符号差值。像素副本可直接交给法线生成器覆盖。 */
    public record Correction(int[] pixels, byte[] gain, byte[] tintShift) {

        private Correction(int[] source) {
            this(source.clone(), new byte[source.length], new byte[source.length]);
            Arrays.fill(gain, (byte) 128);
        }
    }

    private final int width;
    private final int height;
    private final int stride;
    private final int[] source;
    private final int[] tone;
    private final byte[] diagonal;
    private final boolean[] horizontal;
    private final boolean[] vertical;
    private final int[] region;
    private int start;
    private @Nullable Correction output;

    private MetalAlbedo(int width, int height, int stride, int[] source) {
        this.width = width;
        this.height = height;
        this.stride = stride;
        this.source = source;
        tone = new int[width * height];
        diagonal = new byte[tone.length];
        horizontal = new boolean[height];
        vertical = new boolean[width];
        region = new int[tone.length];
    }

    /**
     * 输入为已校验帧布局的 RGBA 快照。只在找到成片的斜向明暗时分配底色副本，未命中返回空。
     * 共享图在此仅生成候选，实际是否使用由绘制该面的材料决定。
     */
    public static @Nullable Correction separate(int[] source, int stride, FrameSize size, int @Nullable [] specular,
                                                boolean storage) {
        int w = size.width(), h = size.height();
        if (w < 5 || h < 5) return null;

        var tile = new MetalAlbedo(w, h, stride, source);
        for (int y = 0; y < source.length / stride; y += h) {
            for (int x = 0; x < stride; x += w) {
                tile.start = y * stride + x;
                tile.process(specular, storage);
            }
        }
        return tile.output;
    }

    /** 只校正 LabPBR 中未自发光的导体，底色和派生法线使用同一分区。 */
    public static boolean nonEmissiveMetal(int specular) {
        return (specular >>> 8 & 255) >= 230 && specular >>> 24 == 255;
    }

    private int offset(int i) {
        return start + i / width * stride + i % width;
    }

    private void process(int @Nullable [] specular, boolean storage) {
        boolean gray = storage;
        int covered = 0;
        for (int i = 0; i < tone.length; i++) {
            int pos = offset(i);
            int pixel = source[pos];
            int alpha = pixel >>> 24;
            boolean metal = specular == null || nonEmissiveMetal(specular[pos]);
            tone[i] = metal && (alpha == 255 || storage && alpha > 0) ? luminance(pixel) : -1;
            if (tone[i] < 0) continue;
            covered++;
            if (gray) {
                // 灰度主色图的边框有时带有极小色差，不应因此跳过整块的染色层。
                int r = pixel & 255, g = pixel >>> 8 & 255, b = pixel >>> 16 & 255;
                gray = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 2;
            }
        }
        if (covered < 6 || storage && (!gray || covered < tone.length * 0.9)) return;

        // 同一行或列上同向的阶跃属于板缝或折边；不允许斜向匹配跨过它们。
        for (int y = 1; y < height - 2; y++) horizontal[y] = step(y * width, width, 1, width);
        for (int x = 1; x < width - 2; x++) vertical[x] = step(x, height, width, 1);
        if (gray) {
            int seams = 0;
            for (boolean edge : horizontal) if (edge) seams++;
            if (seams >= 3) {
                // 横向叠板保留各自的亮暗梯级，只去除同一行内跨板移动的亮带。
                tintPanel(true);
                return;
            }
        }
        Arrays.fill(diagonal, (byte) 0);
        int rising = 0, falling = 0;
        for (int y = 1; y < height - 2; y++) {
            if (horizontal[y]) continue;
            for (int x = 1; x < width - 2; x++) {
                if (vertical[x]) continue;
                int i = y * width + x;
                int a = tone[i], b = tone[i + 1], c = tone[i + width], d = tone[i + width + 1];
                int min = Math.min(Math.min(a, b), Math.min(c, d));
                int max = Math.max(Math.max(a, b), Math.max(c, d));
                if (min < 24 || max - min > 38) continue;
                int along = Math.abs(a - d), across = Math.abs(b - c);
                if (Math.max(along, across) < 7 || 2 * Math.min(along, across) > Math.max(along, across)) continue;
                if (along > across) {
                    diagonal[i] = 1;
                    rising++;
                } else {
                    diagonal[i] = -1;
                    falling++;
                }
            }
        }
        if (Math.max(rising, falling) < 4 || Math.max(rising, falling) * 4 < Math.min(rising, falling) * 5) return;
        if (gray) {
            tintPanel(false);
            return;
        }
        select(rising > falling ? 1 : -1);
        for (int i = 0; i < tone.length; i++) {
            if (diagonal[i] == 2) flatten(i);
        }
    }

    private boolean step(int first, int length, int along, int across) {
        int sum = 0, count = 0, run = 0;
        for (int j = 1; j < length - 1; j++) {
            int i = first + j * along;
            if (tone[i] < 0 || tone[i + across] < 0) {
                run = 0;
                continue;
            }
            // 嵌套边框两端会抵消整行均值。连续同向阶跃仍然是不能跨越的结构边。
            int delta = tone[i] - tone[i + across];
            run = delta >= 12 ? Math.max(run, 0) + 1 : delta <= -12 ? Math.min(run, 0) - 1 : 0;
            if (Math.abs(run) >= 5) return true;
            sum += Math.clamp(delta, -36, 36);
            count++;
        }
        return count >= 3 && Math.abs(sum) > count * 14;
    }

    private void select(int direction) {
        // 先收集连续的 2×2 梯度，再补齐平坦处的小缺口。单个铆钉和孤立亮点不构成反光带。
        int count = 0;
        for (int i = 0; i < tone.length; i++) {
            if (diagonal[i] != direction) continue;
            for (int dy = -width; dy <= width; dy += width) {
                int k = i + dy;
                if (diagonal[k - 1] == direction || diagonal[k + 1] == direction ||
                        dy != 0 && diagonal[k] == direction) {
                    region[count++] = i;
                    break;
                }
            }
        }
        Arrays.fill(diagonal, (byte) 0);
        for (int j = 0; j < count; j++) {
            int i = region[j];
            diagonal[i] = diagonal[i + 1] = diagonal[i + width] = diagonal[i + width + 1] = 2;
        }
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int i = y * width + x;
                if (tone[i] < 24 || diagonal[i] != 0) continue;
                int n = 0;
                if (!vertical[x - 1] && near(i, i - 1)) n++;
                if (!vertical[x] && near(i, i + 1)) n++;
                if (!horizontal[y - 1] && near(i, i - width)) n++;
                if (!horizontal[y] && near(i, i + width)) n++;
                if (n >= 2 || n == 1 && (x == 1 || x == width - 2 || y == 1 || y == height - 2)) diagonal[i] = 1;
            }
        }
    }

    private boolean near(int i, int j) {
        return diagonal[j] == 2 && Math.abs(tone[i] - tone[j]) <= 20;
    }

    private void flatten(int seed) {
        int size = 1;
        region[0] = seed;
        diagonal[seed] = 0;
        for (int j = 0; j < size; j++) {
            int i = region[j], x = i % width, y = i / width;
            if (!vertical[x - 1]) size = visit(i, i - 1, size);
            if (!vertical[x]) size = visit(i, i + 1, size);
            if (!horizontal[y - 1]) size = visit(i, i - width, size);
            if (!horizontal[y]) size = visit(i, i + width, size);
        }
        if (size >= 6) correct(size);
    }

    private void tintPanel(boolean striped) {
        int size = 0;
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int i = y * width + x;
                if (tone[i] >= 24) region[size++] = i;
            }
            if (striped) {
                if (size >= 4) correct(size);
                size = 0;
            }
        }
        if (size >= 6) correct(size);
    }

    private void correct(int size) {
        long sum = 0, weights = 0;
        for (int j = 0; j < size; j++) {
            int i = region[j];
            sum += tone[i];
            weights += source[offset(i)] >>> 24;
        }
        float mean = (float) sum / size;
        float weight = (float) weights / size;
        for (int j = 0; j < size; j++) {
            int i = region[j], pos = offset(i);
            // 只修正光照增益，保留像素本来的色相和少量铸造纹理。
            int gain = Math.clamp(Math.round(128 + 112 * (mean - tone[i]) / tone[i]), 80, 192);
            int color = source[pos];
            int alpha = color >>> 24;
            int shift = alpha == 255 ? 0 : Math.clamp(Math.round((weight - alpha) * 0.875f), -127, 127);
            if (gain == 128 && shift == 0) continue;
            if (output == null) output = new Correction(source);
            int r = Math.min(255, ((color & 255) * gain + 64) >> 7);
            int g = Math.min(255, ((color >>> 8 & 255) * gain + 64) >> 7);
            int b = Math.min(255, ((color >>> 16 & 255) * gain + 64) >> 7);
            output.gain[pos] = (byte) gain;
            output.tintShift[pos] = (byte) shift;
            output.pixels[pos] = (alpha + shift) << 24 | b << 16 | g << 8 | r;
        }
    }

    private int visit(int i, int j, int size) {
        if (diagonal[j] != 0 && Math.abs(tone[i] - tone[j]) <= 38) {
            diagonal[j] = 0;
            region[size++] = j;
        }
        return size;
    }

    private static int luminance(int pixel) {
        return (54 * (pixel & 255) + 183 * (pixel >>> 8 & 255) + 19 * (pixel >>> 16 & 255) + 128) >> 8;
    }
}
