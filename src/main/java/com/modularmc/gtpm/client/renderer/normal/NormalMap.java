package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty;

import org.jspecify.annotations.NullMarked;

import java.util.Arrays;
import java.util.Set;

/** 从底图生成标准 LabPBR 法线图（_n）与高光图（_s），动画帧和 CTM 子图各自独立计算。 */
@NullMarked
public final class NormalMap {

    /** 平面法线（Nx=0, Ny=0, AO=255, Height=255），NativeImage RGBA 字节序。 */
    public static final int FLAT = 0xffff8080;
    private static final float NORMAL_STRENGTH = 0.9f;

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

    /** 原地写入标准 LabPBR _s（R=Smoothness, G=F0/Metal, B=0, A=0），供缺失手工 _s.png 的 Iris 精灵使用。 */
    public static void generateSpecular(String path, int[] pixels) {
        if (emissive(path)) {
            Arrays.fill(pixels, 0);
            return;
        }
        var surface = defaultSurfaceForPath(path);
        int baseSpecular = surface.labPbrSpecular();
        int baseSmooth = baseSpecular & 255;
        int baseF0 = (baseSpecular >>> 8) & 255;
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            if ((pixel >>> 24) == 0) {
                pixels[i] = 0;
                continue;
            }
            int r = pixel & 255, g = (pixel >> 8) & 255, b = (pixel >> 16) & 255;
            float luma = (54 * r + 183 * g + 19 * b) / 65280f;
            // 极暗缝隙略微降低光滑度，避免接缝处出现过强高光。
            float scale = 0.72f + 0.28f * Math.clamp(luma / 0.35f, 0f, 1f);
            int smooth = Math.clamp(Math.round(baseSmooth * scale), 0, 255);
            pixels[i] = smooth | (baseF0 << 8) | (255 << 24);
        }
    }

    /** 仅在无法拿到 BlockState 的贴图级派生（Iris _s.png）中使用的温和默认分类。 */
    public static SurfaceProperty defaultSurfaceForPath(String path) {
        if (path.contains("glass") || path.contains("window") || path.contains("lamp")) {
            return SurfaceProperty.GLASS;
        }
        if (path.contains("wood") || path.contains("plank") || path.contains("log")) {
            return SurfaceProperty.WOOD;
        }
        if (path.contains("rubber") || path.contains("plastic") || path.contains("ptfe") ||
                path.contains("polytetrafluoroethylene")) {
            return SurfaceProperty.POLYMER;
        }
        if (path.contains("brick") || path.contains("stone") || path.contains("concrete") ||
                path.contains("plascrete") || path.contains("ore") || path.contains("sand") ||
                path.contains("dirt") || path.contains("granite") || path.contains("marble") ||
                path.contains("basalt")) {
            return SurfaceProperty.STONE;
        }
        if (path.contains("gem") || path.contains("crystal") || path.contains("quartz") ||
                path.contains("diamond") || path.contains("emerald") || path.contains("ruby") ||
                path.contains("opal")) {
            return SurfaceProperty.CRYSTAL;
        }
        if (path.contains("shiny") || path.contains("bright")) {
            return SurfaceProperty.POLISHED_METAL;
        }
        if (path.contains("casing") || path.contains("machine") || path.contains("pipe") ||
                path.contains("wire") || path.contains("cable") || path.contains("coil") ||
                path.contains("metal") || path.contains("gearbox") || path.contains("boiler") ||
                path.contains("turbine") || path.contains("fusion")) {
            return SurfaceProperty.METAL;
        }
        return SurfaceProperty.STONE;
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

                // 1px 紧凑中心差分，保持像素画边缘锐利；抑制底图平滑斜向渐变的微小梯度，避免整块鼓成枕头。
                float rawDx = (l - r) * 0.5f;
                float rawDy = (b - t) * 0.5f;
                float grad = (float) Math.hypot(rawDx, rawDy);
                float keep = continuous ? 1f : smoothstep(0.03f, 0.14f, grad);
                float dx = rawDx * keep * NORMAL_STRENGTH;
                float dy = rawDy * keep * NORMAL_STRENGTH;
                float invLen = 1f / (float) Math.sqrt(1f + dx * dx + dy * dy);
                float nx = dx * invLen;
                float ny = dy * invLen;

                float recess = 0.25f * (l + r + t + b) - light[i];
                float ao = continuous ? 1f : 1f - Math.clamp(recess * 0.45f, 0f, 0.22f);
                int heightValue = 192 + Math.round(light[i] * 63f);

                pixels[dst] = Math.clamp(Math.round(128f + nx * 127f), 0, 255) |
                        (Math.clamp(Math.round(128f + ny * 127f), 0, 255) << 8) |
                        (Math.clamp(Math.round(255f * ao), 0, 255) << 16) |
                        (heightValue << 24);
            }
        }
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private float sample(int x, int y, int center) {
        if (continuous) return light[Math.floorMod(y, height) * width + Math.floorMod(x, width)];
        if (x < 0 || x >= width || y < 0 || y >= height) return light[center];
        int i = y * width + x;
        return opacity[i] == 0 ? light[center] : light[i];
    }
}
