package com.modularmc.gtpm.api.data.chemical.material.properties;

import com.google.common.collect.ImmutableBiMap;
import org.jspecify.annotations.NullMarked;

/** 材料本身的粗糙度和金属性，供内置地形着色与 LabPBR 高光图共用。 */
@NullMarked
public record SurfaceProperty(float roughness, boolean metallic) implements IMaterialProperty {

    public static final SurfaceProperty MIRROR_METAL = new SurfaceProperty(0.16f, true);
    public static final SurfaceProperty METAL = new SurfaceProperty(0.25f, true);
    public static final SurfaceProperty MATTE_METAL = new SurfaceProperty(0.48f, true);
    public static final SurfaceProperty GLASS = new SurfaceProperty(0.10f, false);
    public static final SurfaceProperty CRYSTAL = new SurfaceProperty(0.22f, false);
    public static final SurfaceProperty POLYMER = new SurfaceProperty(0.50f, false);
    public static final SurfaceProperty WOOD = new SurfaceProperty(0.74f, false);
    public static final SurfaceProperty STONE = new SurfaceProperty(0.86f, false);

    /** 固定纹理的 gtpm.surface 与无材料方块的可选数据包标签共用这些名称。 */
    public static final ImmutableBiMap<String, SurfaceProperty> PRESETS = ImmutableBiMap
            .<String, SurfaceProperty>builder()
            .put("metal", METAL)
            .put("mirror_metal", MIRROR_METAL)
            .put("matte_metal", MATTE_METAL)
            .put("glass", GLASS)
            .put("crystal", CRYSTAL)
            .put("polymer", POLYMER)
            .put("wood", WOOD)
            .put("stone", STONE)
            .build();

    // 与 block_relief.glsl 的低三位索引一致。0 留给流体，重点保留抛光区间的精度。
    private static final float[] ROUGHNESS = { 0.18f, 0.10f, 0.16f, 0.25f, 0.36f, 0.48f, 0.72f, 0.86f };

    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!(roughness >= 0 && roughness <= 1)) {
            throw new IllegalArgumentException("Surface roughness must be in [0, 1] for " + properties.getMaterial());
        }
    }

    /** 选择最接近的粗糙度，第四位标识导体。 */
    public int pack4Bit() {
        int index = 1;
        while (index + 1 < ROUGHNESS.length && roughness * 2 > ROUGHNESS[index] + ROUGHNESS[index + 1]) {
            index++;
        }
        return metallic ? 8 | index : index;
    }

    /** 按 LabPBR 1.3 规范编码高光像素（NativeImage RGBA 字节序：R=平滑度，G=F0/金属，B=0，A=255 表示无自发光）。 */
    public int labPbrSpecular() {
        int smoothness = Math.clamp(Math.round((1f - (float) Math.sqrt(roughness)) * 255f), 0, 255);
        int f0 = metallic ? 255 : roughness <= 0.13f ? 13 : roughness <= 0.30f ? 18 : 10;
        return smoothness | (f0 << 8) | (255 << 24);
    }
}
