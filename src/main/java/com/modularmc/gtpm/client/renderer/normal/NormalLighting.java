package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

import static org.lwjgl.opengl.GL13C.GL_TEXTURE0;

/** 两条地形绘制路径共用世界空间主光。夜间取月亮方向，地平线附近保留少量向上的分量。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class NormalLighting {

    public static final int SAMPLER = 2;
    private static final Vector4f SUN = new Vector4f();
    private static @Nullable ShaderInstance shader;

    private NormalLighting() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), GTPM.id("block_relief"),
                DefaultVertexFormat.BLOCK), program -> shader = program);
    }

    /** xy 为日月共用的世界空间方向，z 是昼夜所需的太阳高度，w 是法线强度。 */
    public static Vector4fc sun() {
        var client = Minecraft.getInstance();
        var level = client.level;
        float angle = level == null ? 0 : level.getSunAngle(client.getTimer().getGameTimeDeltaPartialTick(false));
        float y = Mth.cos(angle);
        return SUN.set(-Mth.sin(angle) * (y < 0 ? -1 : 1), Math.max(0.12f, Math.abs(y)), y,
                GTPMConfigHolder.INSTANCE.client.normals.normalStrength);
    }

    /** 方块与光照图占用前两个采样器，第三个单元完全沿用原版的绑定记录。 */
    public static int binding() {
        return Math.max(0, GlStateManager.TEXTURES[SAMPLER].binding);
    }

    /** 使用进入地形层前保存的活动单元，避免沿用绘制过程中切换的光照图单元。 */
    public static void bind(int texture, int unit) {
        GlStateManager._activeTexture(GL_TEXTURE0 + SAMPLER);
        try {
            GlStateManager._bindTexture(texture);
        } finally {
            GlStateManager._activeTexture(unit);
        }
    }

    public static @Nullable ShaderInstance shader(float cutoff, boolean mipmap) {
        // 异步重编译完成前，旧网格按原材质绘制，不再依赖已释放的法线图集。
        if (NormalAtlas.texture() == 0) {
            if (!mipmap) return GameRenderer.getRendertypeCutoutShader();
            return cutoff == 0 ? GameRenderer.getRendertypeSolidShader() :
                    GameRenderer.getRendertypeCutoutMippedShader();
        }
        var program = shader;
        if (program == null) throw new IllegalStateException("Block normal shader is not loaded");
        var light = sun();
        program.safeGetUniform("SunAndStrength").set(light.x(), light.y(), light.z(), light.w());
        program.safeGetUniform("CutoffAndBias").set(cutoff, mipmap ? 0 : -16f);
        program.setSampler("NormalAtlas", NormalAtlas.texture());
        return program;
    }
}
