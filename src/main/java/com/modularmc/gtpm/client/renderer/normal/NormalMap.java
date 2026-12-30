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

    private NormalMap() {}

    public static boolean accepts(String namespace, String path, Set<String> addons) {
        return (GTPM.MOD_ID.equals(namespace) || addons.contains(namespace)) && path.startsWith("block/");
    }

    /** 只影响自动派生，手工法线仍然优先。机器上的流体接口和镂空覆层可以有浮雕。 */
    public static boolean skip(String path) {
        return !path.startsWith("block/") || path.contains("_bloom") || path.contains("emissive") ||
                path.contains("/fluids/") || path.contains("/fluid/") || path.contains("glass") ||
                path.contains("transparent") || path.contains("translucent");
    }

    /** 每个动画帧独立平铺。连接纹理的十六个象限分别处理，禁止梯度穿过相邻子图。 */
    public static void generate(String path, int[] pixels, int width, int height, int frameWidth, int frameHeight) {
        if (width <= 0 || height <= 0 || frameWidth <= 0 || frameHeight <= 0 ||
                width % frameWidth != 0 || height % frameHeight != 0 || pixels.length != (long) width * height) {
            throw new IllegalArgumentException("Invalid normal map dimensions for " + path);
        }
        if (skip(path)) {
            Arrays.fill(pixels, FLAT);
            return;
        }
        int grid = path.endsWith("_ctm") && frameWidth % 4 == 0 && frameHeight % 4 == 0 ? 4 : 1;
        int w = frameWidth / grid;
        int h = frameHeight / grid;
        float strength = path.contains("/stones/") || path.contains("/material_sets/") ? 4.2f : 3.1f;
        float[] heights = new float[w * h];
        for (int y = 0; y < height; y += h) {
            for (int x = 0; x < width; x += w) {
                emboss(pixels, y * width + x, width, heights, w, h, strength);
            }
        }
    }

    private static void emboss(int[] pixels, int start, int stride, float[] heights, int w, int h, float strength) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int color = pixels[start + y * stride + x];
                float luma = (0.2126f * (color & 255) + 0.7152f * (color >> 8 & 255) +
                        0.0722f * (color >> 16 & 255)) / 255;
                heights[y * w + x] = color >>> 24 == 0 ? -1 : Math.clamp((luma - 0.5f) * 1.18f + 0.5f, 0, 1);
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
                float nw = sample(heights[above + left], center);
                float n = sample(heights[above + x], center);
                float ne = sample(heights[above + right], center);
                float west = sample(heights[row + left], center);
                float east = sample(heights[row + right], center);
                float sw = sample(heights[below + left], center);
                float s = sample(heights[below + x], center);
                float se = sample(heights[below + right], center);

                // Scharr 中心梯度。法线指向高度降低的一侧，图像向下的正方向与切线空间 Y 相反。
                float nx = slope(3 * (nw - ne + sw - se) + 10 * (west - east)) * strength;
                float ny = slope(3 * (sw - nw + se - ne) + 10 * (s - n)) * strength;
                float scale = 127f / (float) Math.sqrt(1 + nx * nx + ny * ny);
                float cavity = (nw + n + ne + west + east + sw + s + se) * 0.125f - center;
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

    private static float slope(float gradient) {
        return Math.copySign(Math.max(0, Math.abs(gradient) / 16 - NOISE), gradient);
    }
}
