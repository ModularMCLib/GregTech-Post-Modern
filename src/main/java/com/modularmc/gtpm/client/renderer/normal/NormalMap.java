package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.util.ModelEventHelper;

import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Set;

/** 从底图生成标准 LabPBR 法线图（_n），动画帧和 CTM 子图各自独立计算。 */
@NullMarked
public final class NormalMap {

    /** 平面法线（Nx=0, Ny=0, AO=255, Height=255），NativeImage RGBA 字节序。 */
    public static final int FLAT = 0xffff8080;

    // 亮度差只有 8 位精度。双边滤波的范围权重只在类初始化时计算一次。
    private static final float[] RANGE = new float[256];

    static {
        for (int i = 0; i < RANGE.length; i++) {
            double d = i / (255.0 * 0.095);
            RANGE[i] = (float) Math.exp(-0.5 * d * d);
        }
    }

    private record Relief(float detail, float edge, float limit, float ao) {

        private static final Relief SHARED = new Relief(0.50f, 1.15f, 0.52f, 0.85f);
        private static final Relief MIRROR = new Relief(0.12f, 0.95f, 0.40f, 0.85f);
        private static final Relief METAL = new Relief(0.28f, 1.15f, 0.45f, 0.85f);
        private static final Relief MATTE = new Relief(0.55f, 1.20f, 0.55f, 0.85f);
        private static final Relief STONE = new Relief(0.85f, 1.45f, 0.68f, 1.05f);
        private static final Relief WOOD = new Relief(0.45f, 1.00f, 0.48f, 0.85f);
        private static final Relief POLYMER = new Relief(0.22f, 0.85f, 0.36f, 0.85f);
        private static final Relief GLASS = new Relief(0.04f, 0.45f, 0.16f, 0.15f);

        private static Relief of(float roughness, boolean metallic) {
            if (metallic) return roughness < 0.20f ? MIRROR : roughness < 0.36f ? METAL : MATTE;
            if (roughness < 0.16f) return GLASS;
            if (roughness < 0.60f) return POLYMER;
            return roughness < 0.80f ? WOOD : STONE;
        }

        private static Relief fromSpecular(int pixel, Relief fallback) {
            int smoothness = pixel & 255, f0 = pixel >>> 8 & 255;
            if (smoothness + f0 <= 1) return fallback;
            float alpha = 1f - smoothness / 255f;
            return of(alpha * alpha, f0 >= 230);
        }

        private float slope(float difference) {
            return limit * (float) Math.tanh(difference * edge / limit);
        }
    }

    private final int width;
    private final int height;
    private final float[] light;
    private final float[] clean;
    private final float[] relief;
    private final Relief[] surfaces;
    private boolean continuous;

    private NormalMap(int width, int height) {
        this.width = width;
        this.height = height;
        int size = width * height;
        light = new float[size];
        clean = new float[size];
        relief = new float[size];
        surfaces = new Relief[size];
    }

    public static boolean accepts(String namespace, String path, Set<String> addons) {
        return (GTPM.MOD_ID.equals(namespace) || addons.contains(namespace)) && path.startsWith("block/");
    }

    /** 发光层本身已经提供光照，保留模型使用的图层命名约定。 */
    public static boolean emissive(String path) {
        return path.endsWith("_emissive") || path.endsWith("_emissive_layer2") || path.endsWith("/emissive") ||
                path.endsWith("_bloom") || path.endsWith("_bloom_ctm");
    }

    /** 底色和法线必须按相同的动画帧和连接纹理子图划分采样范围。 */
    private static FrameSize tileSize(ResourceLocation sprite, int[] pixels, int width, int height, FrameSize frame,
                                      int @Nullable [] specular) {
        if (width <= 0 || height <= 0 || frame.width() <= 0 || frame.height() <= 0 ||
                width % frame.width() != 0 || height % frame.height() != 0 || pixels.length != (long) width * height ||
                (specular != null && specular.length != pixels.length)) {
            throw new IllegalArgumentException("Invalid sprite dimensions for " + sprite);
        }
        if (sprite.getPath().endsWith("_ctm") && frame.width() % 4 == 0 && frame.height() % 4 == 0) {
            return new FrameSize(frame.width() / 4, frame.height() / 4);
        }
        return frame;
    }

    /** 共用图先按模型和贴图元数据筛选，只有储存块的染色层允许分离副色权重。 */
    public static MetalAlbedo.@Nullable Correction separateAlbedo(ResourceLocation sprite, int[] pixels, int width,
                                                                  int height, FrameSize frame,
                                                                  int @Nullable [] specular) {
        if (specular == null && !BlockSurface.isMetalTexture(sprite)) return null;
        var tile = tileSize(sprite, pixels, width, height, frame, specular);
        return MetalAlbedo.separate(pixels, width, tile, specular,
                specular == null && BlockSurface.isStorageLayer(sprite));
    }

    /** 同尺寸的高光图提供逐像素材质。没有声明的共享底图使用中性起伏，由顶点材质控制最终强度。 */
    public static void generateNormal(ResourceLocation sprite, int[] pixels, int width, int height, FrameSize frame,
                                      int @Nullable [] specular) {
        var tile = tileSize(sprite, pixels, width, height, frame, specular);
        if (emissive(sprite.getPath())) {
            Arrays.fill(pixels, FLAT);
            return;
        }
        var fixed = ModelEventHelper.textureSurface(sprite);
        var fallback = fixed == null ? Relief.SHARED : Relief.of(fixed.roughness(), fixed.metallic());
        boolean ctm = tile.width() != frame.width();
        int w = tile.width(), h = tile.height();
        var field = new NormalMap(w, h);
        for (int y = 0; y < height; y += h) {
            for (int x = 0; x < width; x += w) {
                int start = y * width + x;
                field.read(pixels, specular, fallback, start, width, !ctm);
                float peak = field.filter();
                field.encode(pixels, start, width, peak);
            }
        }
    }

    /**
     * 内置图集把边缘的高度压到低四位，高四位分别封住左、右、上、下。内部仍保留完整的 64 级高度。
     * Iris 只接收标准 LabPBR，在可能绕回另一个象限的 CTM 边缘停止视差。
     */
    public static void boundHeight(ResourceLocation sprite, int[] pixels, int width, int height, FrameSize frame,
                                   boolean iris) {
        var tile = tileSize(sprite, pixels, width, height, frame, null);
        int w = tile.width(), h = tile.height();
        if (w == frame.width()) {
            if (w % 2 == 0 && h % 2 == 0 && ModelEventHelper.CTM_SPRITE_CACHE.containsKey(sprite)) {
                w /= 2;
                h /= 2;
            } else if (iris) {
                return;
            }
        }
        for (int y = 0; y < height; y++) {
            int v = y % h;
            int row = v == 0 ? 4 : v == h - 1 ? 8 : 0;
            for (int x = 0; x < width; x++) {
                int u = x % w;
                int edge = row | (u == 0 ? 1 : u == w - 1 ? 2 : 0);
                int i = y * width + x;
                int top = Math.max(192, pixels[i] >>> 24);
                if (w < 2 || h < 2) top = 255;
                else if (edge != 0) top = iris ? 255 : edge << 4 | (255 - top) >> 2;
                pixels[i] = pixels[i] & 0xffffff | top << 24;
            }
        }
    }

    private void read(int[] pixels, int @Nullable [] specular, Relief fallback, int start, int stride,
                      boolean allowWrap) {
        int rgb = -1, translucent = 0;
        boolean singleColor = true;
        for (int i = 0; i < light.length; i++) {
            int source = start + i / width * stride + i % width;
            int pixel = pixels[source];
            int alpha = pixel >>> 24;
            surfaces[i] = specular == null ? fallback : Relief.fromSpecular(specular[source], fallback);
            if (alpha == 0) {
                light[i] = -1;
                allowWrap = false;
                continue;
            }
            if (surfaces[i] == Relief.GLASS) allowWrap = false;
            if (alpha < 255) translucent++;
            if (rgb == -1) rgb = pixel & 0xffffff;
            singleColor &= rgb == (pixel & 0xffffff);
            int r = pixel & 255, g = pixel >>> 8 & 255, b = pixel >>> 16 & 255;
            light[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
        }
        continuous = allowWrap && translucent > light.length / 2;
        if (continuous && singleColor) {
            // 单色半透明流体的波纹全部在 alpha 中。
            for (int i = 0; i < light.length; i++) {
                light[i] = (pixels[start + i / width * stride + i % width] >>> 24) / 255f;
            }
        }
    }

    private int sample(int x, int y, int center) {
        if (continuous) return Math.floorMod(y, height) * width + Math.floorMod(x, width);
        int index = Math.clamp(y, 0, height - 1) * width + Math.clamp(x, 0, width - 1);
        return light[index] < 0 ? center : index;
    }

    private float filter() {
        float peak = 0f;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                var surface = surfaces[i];
                boolean polish = surface == Relief.SHARED || surface == Relief.METAL || surface == Relief.MIRROR;
                clean[i] = polish && !continuous && light[i] >= 0 ? suppressSheen(x, y, i) : light[i];
            }
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                if (light[i] < 0) continue;
                float center = clean[i];
                float sum = 0, weights = 1.5f;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        int j = sample(x + dx, y + dy, i);
                        if (surfaces[i] != surfaces[j]) continue;
                        float difference = clean[j] - center;
                        float weight = RANGE[Math.round(Math.abs(difference) * 255f)];
                        sum += difference * weight;
                        weights += weight;
                    }
                }
                // 结构层保留台阶和边框，只有与结构层的差值按材质衰减。
                relief[i] = center + (1f - surfaces[i].detail) * (sum / weights);
                // 每个子图使用同一个基面。至少两个相邻像素支持的亮度才算外露面。
                if (x > 0 && light[i - 1] >= 0) peak = Math.max(peak, Math.min(relief[i], relief[i - 1]));
                if (y > 0 && light[i - width] >= 0) peak = Math.max(peak, Math.min(relief[i], relief[i - width]));
            }
        }
        return peak;
    }

    private float suppressSheen(int x, int y, int i) {
        float c = light[i];
        if (x == 0 || y == 0 || x == width - 1 || y == height - 1) return c;
        // 对角线上必须两侧连续，另一条对角线上必须是亮峰。孤立铆钉、横竖接缝不满足这两个条件。
        float a = Math.abs(light[i - width - 1] - c) + Math.abs(light[i + width + 1] - c);
        float b = Math.abs(light[i - width + 1] - c) + Math.abs(light[i + width - 1] - c);
        if (Math.min(a, b) >= 0.08f || Math.max(a, b) <= 0.14f) return c;
        float left = light[i - 1], right = light[i + 1], up = light[i - width], down = light[i + width];
        float min = Math.min(Math.min(left, right), Math.min(up, down));
        float max = Math.max(Math.max(left, right), Math.max(up, down));
        if (min < 0) return c;
        float median = (left + right + up + down - min - max) * 0.5f;
        return c - median > 0.04f ? c + (median - c) * 0.65f : c;
    }

    private void encode(int[] pixels, int start, int stride, float peak) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x, dst = start + y * stride + x;
                if (light[i] < 0) {
                    pixels[dst] = FLAT;
                    continue;
                }
                float l = relief[sample(x - 1, y, i)], r = relief[sample(x + 1, y, i)];
                float t = relief[sample(x, y - 1, i)], b = relief[sample(x, y + 1, i)];
                var surface = surfaces[i];
                float dx = surface.slope(l - r), dy = surface.slope(b - t);
                float scale = 127f / (float) Math.sqrt(1f + dx * dx + dy * dy);
                float recess = (l + r + t + b) * 0.25f - relief[i];
                float ao = continuous ? 1f : 1f - Math.clamp(recess * surface.ao, 0f, 0.38f);
                int h = 255;
                if (!continuous && surface != Relief.GLASS && pixels[dst] >>> 24 == 255) {
                    // 只把结构落差写成凹陷，忽略铸面颗粒。暗金属和亮金属使用相同的高度范围。
                    float depth = Math.clamp((peak - relief[i] - 0.02f) * 2.8f, 0f, 1f);
                    h -= Math.round(depth * 63f);
                }
                pixels[dst] = Math.round(128f + dx * scale) | Math.round(128f + dy * scale) << 8 |
                        Math.round(255f * ao) << 16 | h << 24;
            }
        }
    }
}
