package com.modularmc.gtpm.client.bloom;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.core.mixins.client.bloom.LevelRendererAccessor;
import com.modularmc.gtpm.core.mixins.client.bloom.PostChainAccessor;

import com.modularmc.mmclutils.api.function.IntObjectConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.ApiStatus;
import org.joml.Matrix4f;

import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import static com.modularmc.gtpm.client.bloom.BloomShaderManager.BLOOM_TARGET;

/**
 * The actual rendering logic for bloom
 */
@ApiStatus.Internal
@UtilityClass
public class BloomRenderer {

    static final ReadWriteLock BLOOM_RENDER_LOCK = new ReentrantReadWriteLock();

    @ApiStatus.Internal
    static void renderBloom(Camera camera, PoseStack poseStack, Frustum frustum, Matrix4f modelViewMatrix,
                            Matrix4f projectionMatrix, float partialTicks, LevelRenderer levelRenderer,
                            ProfilerFiller profilerFiller) {
        renderBloomInput(camera, poseStack, frustum, modelViewMatrix, projectionMatrix, partialTicks, levelRenderer,
                profilerFiller);
        processPostEffect(partialTicks, profilerFiller);
    }

    @ApiStatus.Internal
    public static void renderBloomInput(Camera camera, PoseStack poseStack, Frustum frustum, Matrix4f modelViewMatrix,
                                        Matrix4f projectionMatrix, float partialTicks, LevelRenderer levelRenderer,
                                        ProfilerFiller profilerFiller) {
        if (!BloomShaderManager.isBloomActive()) return;

        Vec3 camPos = camera.getPosition();

        profilerFiller.push("gtceu:bloom");
        try {
            setupBloomShaderUniforms();

            GTRenderTypes.bloom().setupRenderState();
            try {
                renderSpecialBloom(camera, poseStack, frustum, partialTicks, profilerFiller);

                ((LevelRendererAccessor) levelRenderer).invokeRenderSectionLayer(GTRenderTypes.bloom(),
                        camPos.x, camPos.y, camPos.z, modelViewMatrix, projectionMatrix);
                GTRenderTypes.bloom().setupRenderState();
            } finally {
                // clear state. again.
                GTRenderTypes.bloom().clearRenderState();
            }
        } finally {
            profilerFiller.pop();
        }
    }

    @ApiStatus.Internal
    public static void processPostEffect(float partialTicks, ProfilerFiller profilerFiller) {
        if (!BloomShaderManager.isBloomActive()) return;

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget mainTarget = minecraft.getMainRenderTarget();

        profilerFiller.push("processPostEffect");
        try {
            BloomShaderManager.BLOOM_CHAIN.process(partialTicks);

            mainTarget.bindWrite(false);

            RenderSystem.enableBlend();
            try {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

                BLOOM_TARGET.blitToScreen(mainTarget.viewWidth, mainTarget.viewHeight, false);
            } finally {
                BLOOM_TARGET.unbindRead();
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
        } finally {
            profilerFiller.pop();
        }
    }

    @ApiStatus.Internal
    public static void processPostEffectAfterLevel(float partialTicks) {
        processPostEffect(partialTicks, InactiveProfiler.INSTANCE);
    }

    static void renderSpecialBloom(Camera camera, PoseStack poseStack, Frustum frustum, float partialTicks,
                                   ProfilerFiller profilerFiller) {
        profilerFiller.push("special");
        try {
            // render state is set up & cleared in calling function

            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                BloomHandler.initializeScheduledRenders();
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
            if (!BloomHandler.BLOOM_RENDERS.isEmpty()) {
                EffectRenderContext context = EffectRenderContext.getInstance().update(camera, frustum, partialTicks);

                BLOOM_RENDER_LOCK.readLock().lock();
                try {
                    BloomHandler.BLOOM_RENDERS.forEach((renderSetup, list) -> {
                        BufferBuilder buffer = renderSetup == null ? new BufferBuilder(
                                new ByteBufferBuilder(GTRenderTypes.bloom().bufferSize()),
                                GTRenderTypes.bloom().mode(), GTRenderTypes.bloom().format()) :
                                renderSetup.createBuffer();
                        list.draw(poseStack, buffer, context);
                    });
                } finally {
                    BLOOM_RENDER_LOCK.readLock().unlock();
                }

                BLOOM_RENDER_LOCK.writeLock().lock();
                try {
                    BloomHandler.removeInvalidatedRenders();
                } finally {
                    BLOOM_RENDER_LOCK.writeLock().unlock();
                }
            }
        } finally {
            profilerFiller.pop();
        }
    }

    @ApiStatus.Internal
    static void setupBloomShaderUniforms() {
        final var config = GTPMConfigHolder.INSTANCE.client.bloom;

        // Forcefully insert config values to shader
        modifyBloomPostShaders((index, shader) -> {
            shader.safeGetUniform("DepthNear").set(GameRenderer.PROJECTION_Z_NEAR);
            shader.safeGetUniform("DepthFar").set(Minecraft.getInstance().gameRenderer.getDepthFar());

            // look for blur steps & change their blur strength to match the config
            if (shader.getName().contains("blur")) {
                if (index % 2 == 0) {
                    shader.safeGetUniform("BlurDir").set(0.0f, config.step);
                } else {
                    shader.safeGetUniform("BlurDir").set(config.step, 0.0f);
                }
            }

            shader.safeGetUniform("BloomStrength").set(config.strength);
            shader.safeGetUniform("BaseBrightness").set(config.baseBrightness);
            shader.safeGetUniform("MinBrightness").set(config.minBrightness);
            shader.safeGetUniform("MaxBrightness").set(config.maxBrightness);
        });
    }

    static void modifyBloomPostShaders(IntObjectConsumer<EffectInstance> consumer) {
        // Forcefully insert config values to shader
        List<PostPass> passes = ((PostChainAccessor) BloomShaderManager.BLOOM_CHAIN).getPasses();
        for (int i = 0; i < passes.size(); i++) {
            PostPass pass = passes.get(i);
            consumer.accept(i, pass.getEffect());
        }
    }
}
