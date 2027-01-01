package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;

import org.jspecify.annotations.NullMarked;

import java.util.Arrays;
import java.util.Set;

/** 从底图生成标准 LabPBR 法线图（_n），动画帧和 CTM 子图各自独立计算。 */
@NullMarked
public final class NormalMap {

    /** 平面法线（Nx=0, Ny=0, AO=255, Height=255），NativeImage RGBA 字节序。 */
    public static final int FLAT = 0xffff8080;
    private static final float NORMAL_STRENGTH = 1.45f;

    private final int width;
    private final int height;
    private final float[] light;
    private final float[] opacity;
    private boolean continuous;

    private NormalMap(int width, int height) {
        this.width = width;
        this.height = height;
        int size = width * height;
        light = new float[size];
        opacity = new float[size];
    }

    public static boolean accepts(String namespace, String path, Set<String> addons) {
        return (GTPM.MOD_ID.equals(namespace) || addons.contains(namespace)) && path.startsWith("block/");
    }

    /** 发光层本身已经提供光照，保留模型使用的图层命名约定。 */
    public static boolean emissive(String path) {
        return path.endsWith("_emissive") || path.endsWith("_emissive_layer2") || path.endsWith("/emissive") ||
                path.endsWith("_bloom") || path.endsWith("_bloom_ctm");
    }

    /** 原地写入标准 LabPBR _n（R=Nx, G=Ny, B=AO, A=Height），内置渲染与 Iris 共用同一套输出。 */
    public static void generateNormal(String path, int[] pixels, int width, int height,
                                      int frameWidth, int frameHeight) {
        if (width <= 0 || height <= 0 || frameWidth <= 0 || frameHeight <= 0 ||
                width % frameWidth != 0 || height % frameHeight != 0 || pixels.length != (long) width * height) {
            throw new IllegalArgumentException("Invalid sprite dimensions for " + path);
        }
        if (emissive(path)) {
            Arrays.fill(pixels, FLAT);
            return;
        }
        int grid = path.endsWith("_ctm") && frameWidth % 4 == 0 && frameHeight % 4 == 0 ? 4 : 1;
        int w = frameWidth / grid, h = frameHeight / grid;
        var field = new NormalMap(w, h);
        for (int y = 0; y < height; y += h) {
            for (int x = 0; x < width; x += w) {
                field.frame(pixels, y * width + x, width);
            }
        }
    }

    private void frame(int[] pixels, int start, int stride) {
        int rgb = -1, visible = 0, translucent = 0;
        boolean singleColor = true;
        for (int i = 0; i < light.length; i++) {
            int pixel = pixels[start + i / width * stride + i % width];
            opacity[i] = (pixel >>> 24) / 255f;
            if (opacity[i] == 0) {
                light[i] = 0;
                continue;
            }
            if (opacity[i] < 1) translucent++;
            if (rgb == -1) rgb = pixel & 0xffffff;
            singleColor &= rgb == (pixel & 0xffffff);
            int r = pixel & 255, g = (pixel >> 8) & 255, b = (pixel >> 16) & 255;
            light[i] = (54 * r + 183 * g + 19 * b) / 65280f;
            visible++;
        }

        // 单色半透明图的细节全在 alpha，例如流体纹理。
        continuous = translucent > visible / 2 && visible == light.length;
        if (continuous && singleColor) System.arraycopy(opacity, 0, light, 0, light.length);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x, dst = start + y * stride + x;
                if (opacity[i] == 0) {
                    pixels[dst] = FLAT;
                    continue;
                }
                float l = sample(x - 1, y, i), r = sample(x + 1, y, i);
                float t = sample(x, y - 1, i), b = sample(x, y + 1, i);

                // 1px 紧凑中心差分，保留边框、铆钉与砖缝的清晰立体感，不把像素画糊成宽边。
                float dx = (l - r) * NORMAL_STRENGTH;
                float dy = (b - t) * NORMAL_STRENGTH;
                float invLen = 1f / (float) Math.sqrt(1f + dx * dx + dy * dy);
                float nx = dx * invLen;
                float ny = dy * invLen;

                float recess = 0.25f * (l + r + t + b) - light[i];
                float ao = continuous ? 1f : 1f - Math.clamp(recess * 0.65f, 0f, 0.32f);
                int heightValue = 192 + Math.round(light[i] * 63f);

                pixels[dst] = Math.clamp(Math.round(128f + nx * 127f), 0, 255) |
                        (Math.clamp(Math.round(128f + ny * 127f), 0, 255) << 8) |
                        (Math.clamp(Math.round(255f * ao), 0, 255) << 16) |
                        (heightValue << 24);
            }
        }
    }

    private float sample(int x, int y, int center) {
        if (continuous) return light[Math.floorMod(y, height) * width + Math.floorMod(x, width)];
        if (x < 0 || x >= width || y < 0 || y >= height) return light[center];
        int i = y * width + x;
        return opacity[i] == 0 ? light[center] : light[i];
    }
}
