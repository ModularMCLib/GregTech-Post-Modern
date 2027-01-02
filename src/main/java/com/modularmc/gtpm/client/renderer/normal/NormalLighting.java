package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlSampler;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL33C.*;

/** 两条地形绘制路径共用本帧天空的主光。夜间取月亮方向，地平线附近保留少量向上的分量。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class NormalLighting {

    // Sodium 的前三个单元分别为方块图集、光照图和区段时间。
    public static final int SAMPLER = 3;
    private static final Vector4f SUN = new Vector4f();
    private static final RenderPipeline SOLID = terrain("solid", 0);
    private static final RenderPipeline CUTOUT = terrain("cutout", 0.5f);
    private static final RenderPipeline TRANSLUCENT = terrain("translucent", 0.01f);
    private static @Nullable DynamicUniformStorage<Light> lighting;

    private NormalLighting() {}

    private record Light(float x, float y, float z, float strength) implements DynamicUniformStorage.DynamicUniform {
        @Override
        public void write(ByteBuffer buffer) {
            buffer.putFloat(x).putFloat(y).putFloat(z).putFloat(strength);
        }
    }

    private static RenderPipeline terrain(String layer, float cutoff) {
        var shader = GTPM.id("core/block_relief");
        var pipeline = RenderPipeline.builder(RenderPipelines.TERRAIN_SNIPPET)
                .withLocation(GTPM.id("pipeline/relief_" + layer))
                .withVertexShader(shader).withFragmentShader(shader)
                .withUniform("SurfaceLighting", UniformType.UNIFORM_BUFFER)
                .withSampler("NormalAtlas");
        if (cutoff > 0) pipeline.withShaderDefine("ALPHA_CUTOUT", cutoff);
        if (cutoff == 0.01f) pipeline.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
        return pipeline.build();
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(SOLID);
        event.registerPipeline(CUTOUT);
        event.registerPipeline(TRANSLUCENT);
    }

    /** 映射统一缓冲必须在打开地形 RenderPass 前完成。 */
    public static GpuBufferSlice prepareLight() {
        if (lighting == null) lighting = new DynamicUniformStorage<>("GTPM surface light", 16, 2);
        var sun = sun();
        return lighting.writeUniform(new Light(sun.x(), sun.y(), sun.z(), NormalAtlas.view() == null ? 0 : sun.w()));
    }

    /** 忽略线框和第三方管线，保持原版固体、裁剪、透明层之间的提交顺序。 */
    public static RenderPipeline terrain(RenderPass pass, RenderPipeline original, GpuBufferSlice light) {
        RenderPipeline pipeline;
        if (original == RenderPipelines.SOLID_TERRAIN) pipeline = SOLID;
        else if (original == RenderPipelines.CUTOUT_TERRAIN) pipeline = CUTOUT;
        else if (original == RenderPipelines.TRANSLUCENT_TERRAIN) pipeline = TRANSLUCENT;
        else return original;
        var view = NormalAtlas.view();
        pass.setUniform("SurfaceLighting", light);
        // 旧网格在重编译期间仍可能携带 UV2 标记，关闭法线后也需要还原光照字节。
        pass.bindTexture("NormalAtlas", view == null ? Minecraft.getInstance().gameRenderer.lightmap() : view,
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
        return pipeline;
    }

    @SubscribeEvent
    public static void endFrame(RenderFrameEvent.Post event) {
        if (lighting != null) lighting.endFrame();
    }

    @SubscribeEvent
    public static void shutdown(GameShuttingDownEvent event) {
        if (lighting != null) {
            lighting.close();
            lighting = null;
        }
    }

    /** xy 为日月共用的世界空间方向，z 为太阳高度，w 为法线强度。 */
    public static Vector4fc sun() {
        float angle = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.skyRenderState.sunAngle;
        float y = Mth.cos(angle);
        return SUN.set(-Mth.sin(angle) * (y < 0 ? -1 : 1), Math.max(0.12f, Math.abs(y)), y,
                GTPMConfigHolder.INSTANCE.client.normals.normalStrength);
    }

    /** Sodium 直接提交 OpenGL 批次。退出时将图集单元和采样器归还给调用方。 */
    public static Binding bind() {
        return new Binding();
    }

    public static final class Binding implements AutoCloseable {

        private final int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        private final int texture;
        private final int sampler;

        private Binding() {
            var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true);
            glActiveTexture(GL_TEXTURE0 + SAMPLER);
            texture = glGetInteger(GL_TEXTURE_BINDING_2D);
            sampler = glGetInteger(GL_SAMPLER_BINDING);
            glBindTexture(GL_TEXTURE_2D, NormalAtlas.texture());
            glBindSampler(SAMPLER, ((GlSampler) nearest).getId());
            glActiveTexture(unit);
        }

        @Override
        public void close() {
            int active = glGetInteger(GL_ACTIVE_TEXTURE);
            glActiveTexture(GL_TEXTURE0 + SAMPLER);
            glBindTexture(GL_TEXTURE_2D, texture);
            glBindSampler(SAMPLER, sampler);
            glActiveTexture(active);
        }
    }
}
