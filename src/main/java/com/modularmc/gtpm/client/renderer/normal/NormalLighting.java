package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

/** 两条地形绘制路径共用世界空间主光。夜间取月亮方向，地平线附近保留少量向上的分量。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class NormalLighting {

    private static final Vector4f SUN = new Vector4f();
    private static @Nullable ShaderInstance shader;

    private NormalLighting() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), GTPM.id("block_relief"),
                DefaultVertexFormat.BLOCK), program -> shader = program);
    }

    public static Vector4fc sun() {
        var client = Minecraft.getInstance();
        var level = client.level;
        float angle = level == null ? 0 : level.getSunAngle(client.getTimer().getGameTimeDeltaPartialTick(false));
        float y = Mth.cos(angle);
        return SUN.set(-Mth.sin(angle) * (y < 0 ? -1 : 1), Math.max(0.12f, Math.abs(y)), 0,
                GTPMConfigHolder.INSTANCE.client.normals.normalStrength);
    }

    public static ShaderInstance shader(float cutoff, boolean mipmap) {
        var program = shader;
        if (program == null) throw new IllegalStateException("Block normal shader is not loaded");
        var light = sun();
        program.safeGetUniform("SunAndStrength").set(light.x(), light.y(), light.z(), light.w());
        program.safeGetUniform("CutoffAndBias").set(cutoff, mipmap ? 0 : -16f);
        program.setSampler("NormalAtlas", NormalAtlas.texture());
        return program;
    }
}
