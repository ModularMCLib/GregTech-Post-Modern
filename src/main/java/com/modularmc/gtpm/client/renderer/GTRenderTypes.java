package com.modularmc.gtpm.client.renderer;

import com.modularmc.gtpm.client.renderer.normal.NormalLighting;

import net.minecraft.Util;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

@OnlyIn(Dist.CLIENT)
public class GTRenderTypes extends RenderType {

    public static final RenderType HOT_CABLE = RenderType.create("gtpm:hot_cable", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, RenderType.SMALL_BUFFER_SIZE, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .createCompositeState(false));

    private static final RenderType LIGHT_RING = RenderType.create("light_ring", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLE_STRIP, RenderType.SMALL_BUFFER_SIZE, false, false,
            RenderType.CompositeState.builder()
                    .setCullState(NO_CULL)
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .createCompositeState(false));

    // 帧缓冲由当前视图绑定。绘制发光面时只能测试世界深度，不能清空或改写它。
    private static final RenderType BLOOM = RenderType.create("gtpm:bloom", DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS, RenderType.SMALL_BUFFER_SIZE, false, false,
            RenderType.CompositeState.builder()
                    // 矿石等模型会在同一面叠加多层颜色，透明像素不能覆盖先前写入的发光层。
                    .setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setLightmapState(LIGHTMAP)
                    .setTextureState(BLOCK_SHEET_MIPPED)
                    .createCompositeState(false));

    // 三种原版层的透明度裁剪与 mip 采样各不相同，必须保留原来的绘制次序。
    public static final RenderType NORMAL_SOLID = normal("normal_solid", 0, true);
    public static final RenderType NORMAL_MIPPED = normal("normal_mipped", 0.5f, true);
    public static final RenderType NORMAL_CUTOUT = normal("normal_cutout", 0.1f, false);

    public static @Nullable RenderType normalLayer(RenderType layer) {
        if (layer == solid()) return NORMAL_SOLID;
        if (layer == cutoutMipped()) return NORMAL_MIPPED;
        if (layer == cutout()) return NORMAL_CUTOUT;
        return null;
    }

    private static RenderType normal(String name, float cutoff, boolean mipmap) {
        return RenderType.create("gtpm:" + name, DefaultVertexFormat.BLOCK,
                VertexFormat.Mode.QUADS, 16384, true, false,
                RenderType.CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> NormalLighting.shader(cutoff, mipmap)))
                        .setLightmapState(LIGHTMAP)
                        .setTextureState(mipmap ? BLOCK_SHEET_MIPPED : BLOCK_SHEET)
                        .createCompositeState(true));
    }

    private static final RenderType MONITOR = RenderType.create("central_monitor",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, false,
            RenderType.CompositeState.builder()
                    .setCullState(NO_CULL)
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .createCompositeState(false));

    private static final Function<ResourceLocation, RenderType> GUI_TEXTURE = Util.memoize((texture) -> {
        return create("gui_texture", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS,
                RenderType.TRANSIENT_BUFFER_SIZE, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_TEXT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));
    });

    private GTRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                          boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    public static RenderType lightRing() {
        return LIGHT_RING;
    }

    public static RenderType bloom() {
        return BLOOM;
    }

    public static RenderType getMonitor() {
        return MONITOR;
    }

    public static RenderType guiTexture(ResourceLocation texture) {
        return GUI_TEXTURE.apply(texture);
    }
}
