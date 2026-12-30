package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;

import org.jspecify.annotations.NullMarked;

import java.util.Arrays;
import java.util.Set;

/** 在单帧内将漫反射像素转换为 LabPBR 1.3 数据。整数按 NativeImage 的 ABGR 顺序打包。 */
@NullMarked
public final class NormalMap {

    public static final int FLAT = 0xFFFF8080;
    private static final float NOISE = 3f / 255;
    private static final float CONTRAST_THRESHOLD = 0.05f;
    private static final float MAX_STEP = 0.2f;
    private static final float WHITE_INTENSITY = (float) Math.sqrt(3);

    private NormalMap() {}

    public static boolean accepts(String namespace, String path, Set<String> addons) {
        return (GTPM.MOD_ID.equals(namespace) || addons.contains(namespace)) && path.startsWith("block/");
    }

    /** 每个动画帧独立平铺。连接纹理的十六个象限分别处理，禁止梯度穿过相邻子图。 */
    public static void generate(String path, int[] pixels, int width, int height, int frameWidth, int frameHeight) {
        if (width <= 0 || height <= 0 || frameWidth <= 0 || frameHeight <= 0 ||
                width % frameWidth != 0 || height % frameHeight != 0 || pixels.length != (long) width * height) {
            throw new IllegalArgumentException("Invalid normal map dimensions for " + path);
        }
        if (!path.startsWith("block/")) {
            Arrays.fill(pixels, FLAT);
            return;
        }
        int grid = path.endsWith("_ctm") && frameWidth % 4 == 0 && frameHeight % 4 == 0 ? 4 : 1;
        int w = frameWidth / grid;
        int h = frameHeight / grid;
        float strength = path.contains("/stones/") || path.contains("/material_sets/") ? 4.2f : 3.1f;
        float[] heights = new float[w * h];
        float[] intensity = new float[w * h];
        for (int y = 0; y < height; y += h) {
            for (int x = 0; x < width; x += w) {
                emboss(pixels, y * width + x, width, heights, intensity, w, h, strength);
            }
        }
    }

    private static void emboss(int[] pixels, int start, int stride, float[] heights, float[] intensity,
                               int w, int h, float strength) {
        int rgb = -1, minAlpha = 255, maxAlpha = 0;
        boolean monochrome = true;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int color = pixels[start + y * stride + x];
                int i = y * w + x;
                int alpha = color >>> 24;
                if (alpha == 0) {
                    heights[i] = intensity[i] = -1;
                    continue;
                }
                if (monochrome) {
                    if (rgb == -1) rgb = color & 0xffffff;
                    monochrome = rgb == (color & 0xffffff);
                    minAlpha = Math.min(minAlpha, alpha);
                    maxAlpha = Math.max(maxAlpha, alpha);
                }
                float r = (color & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color >> 16 & 255) / 255f;
                // 高度与腔体取感知亮度。斜率参考 Complementary 的 RGB 长度，让饱和彩色面也保留纹理细节。
                float luma = 0.2126f * r + 0.7152f * g + 0.0722f * b;
                float opacity = Math.min(1, alpha * (1.5f / 255));
                heights[i] = Math.clamp((luma - 0.5f) * 1.18f + 0.5f, 0, 1) * opacity;
                intensity[i] = (float) Math.sqrt(r * r + g * g + b * b) * opacity;
            }
        }
        // 原油等动画把全部纹理细节放在透明度里。单色帧用有效像素的透明度作高度，避免放大微小抖动。
        if (monochrome && maxAlpha > minAlpha) {
            float range = Math.max(16, maxAlpha - minAlpha);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int alpha = pixels[start + y * stride + x] >>> 24;
                    if (alpha == 0) continue;
                    float height = (alpha - minAlpha) / range;
                    heights[y * w + x] = height;
                    intensity[y * w + x] = height * WHITE_INTENSITY;
                }
            }
        }
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int above = y == 0 ? (h - 1) * w : row - w;
            int below = y == h - 1 ? 0 : row + w;
            for (int x = 0; x < w; x++) {
                int index = start + y * stride + x;
                float center = heights[row + x];
                if (center < 0) {
                    pixels[index] = FLAT;
                    continue;
                }
                int left = x == 0 ? w - 1 : x - 1;
                int right = x == w - 1 ? 0 : x + 1;
                // 先逐邻点去噪和限幅，再用 Scharr 权重合成。透明邻居不贡献梯度或遮蔽。
                float value = intensity[row + x];
                float nw = step(intensity[above + left], value);
                float n = step(intensity[above + x], value);
                float ne = step(intensity[above + right], value);
                float west = step(intensity[row + left], value);
                float east = step(intensity[row + right], value);
                float sw = step(intensity[below + left], value);
                float s = step(intensity[below + x], value);
                float se = step(intensity[below + right], value);

                // 图像向下为正，切线空间 Y 向上为正。
                float nx = (3 * (nw - ne + sw - se) + 10 * (west - east)) * (strength / 16);
                float ny = (3 * (sw - nw + se - ne) + 10 * (s - n)) * (strength / 16);
                float scale = 127f / (float) Math.sqrt(1 + nx * nx + ny * ny);
                float cavity = (sample(heights[above + left], center) + sample(heights[above + x], center) +
                        sample(heights[above + right], center) + sample(heights[row + left], center) +
                        sample(heights[row + right], center) + sample(heights[below + left], center) +
                        sample(heights[below + x], center) + sample(heights[below + right], center)) * 0.125f - center;
                int ao = 255 - Math.clamp(Math.round((cavity - NOISE) * 250), 0, 105);
                int height = 192 + Math.round(center * 63);
                pixels[index] = height << 24 | ao << 16 | Math.round(128 + ny * scale) << 8 |
                        Math.round(128 + nx * scale);
            }
        }
    }

    private static float sample(float neighbour, float center) {
        return neighbour < 0 ? center : neighbour;
    }

    private static float step(float neighbour, float center) {
        if (neighbour < 0) return 0;
        float delta = neighbour - center;
        return Math.copySign(Math.clamp(Math.abs(delta) - CONTRAST_THRESHOLD, 0, MAX_STEP), delta);
    }
}
