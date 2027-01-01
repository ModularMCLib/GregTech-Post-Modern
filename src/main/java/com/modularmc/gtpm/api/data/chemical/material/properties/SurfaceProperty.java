package com.modularmc.gtpm.api.data.chemical.material.properties;

import org.jspecify.annotations.NullMarked;

/** 材料本身的粗糙度和金属性，供内置地形着色与 LabPBR 高光图共用。 */
@NullMarked
public record SurfaceProperty(float roughness, boolean metallic) implements IMaterialProperty {

    public static final SurfaceProperty GLASS = new SurfaceProperty(0.12f, false);
    public static final SurfaceProperty POLISHED_METAL = new SurfaceProperty(0.25f, true);
    public static final SurfaceProperty CRYSTAL = new SurfaceProperty(0.30f, false);
    public static final SurfaceProperty METAL = new SurfaceProperty(0.42f, true);
    public static final SurfaceProperty POLYMER = new SurfaceProperty(0.48f, false);
    public static final SurfaceProperty WOOD = new SurfaceProperty(0.72f, false);
    public static final SurfaceProperty STONE = new SurfaceProperty(0.86f, false);

    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!(roughness >= 0 && roughness <= 1)) {
            throw new IllegalArgumentException("Surface roughness must be in [0, 1] for " + properties.getMaterial());
        }
    }

    /** 打包为四位顶点材质：低三位存 1..7 量化粗糙度，第四位表示金属。零保留给流体。 */
    public int pack4Bit() {
        int quantized = Math.clamp(Math.round(roughness * 6f) + 1, 1, 7);
        return metallic ? (8 | quantized) : quantized;
    }

    /** 按 LabPBR 1.3 规范编码高光像素（NativeImage RGBA 字节序：R=平滑度，G=F0/金属，B=0，A=255 表示无自发光）。 */
    public int labPbrSpecular() {
        int smoothness = Math.clamp(Math.round((1f - (float) Math.sqrt(roughness)) * 255f), 0, 255);
        int f0 = metallic ? 255 : (roughness <= 0.30f ? 16 : 10);
        return smoothness | (f0 << 8) | (255 << 24);
    }
}
