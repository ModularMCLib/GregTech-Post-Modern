package com.modularmc.gtpm.client.bloom;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.bloom.render.BloomPipeline;
import com.modularmc.gtpm.client.bloom.render.RenderState;
import com.modularmc.gtpm.client.particle.OverheatParticles;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.ProjectedSize;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.config.GTPMConfigHolder.ClientConfigs.BloomOptions;
import com.modularmc.gtpm.core.mixins.client.bloom.LevelRendererAccessor;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

/** 主视图从进入世界绘制到 AFTER_LEVEL 分发结束只提交一次。所有操作均在渲染线程执行。 */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class BloomFrame {

    private static final DynamicEmission DYNAMIC = new DynamicEmission();
    private static @Nullable BloomPipeline pipeline;
    private static @Nullable BloomFrame current;
    private static boolean failed;
    private static boolean automaticEmission = true;

    private final ClientLevel level;
    private final ProjectedSize projection;
    private final RenderTarget target;
    private final int color;
    private final int depth;
    private final int width;
    private final int height;
    private final BloomOptions options = GTPMConfigHolder.INSTANCE.client.bloom;
    private boolean collected;

    private BloomFrame(Minecraft client) {
        level = client.level;
        target = client.getMainRenderTarget();
        color = target.getColorTextureId();
        depth = target.getDepthTextureId();
        width = target.viewWidth;
        height = target.viewHeight;
        projection = new ProjectedSize(client.gameRenderer.getMainCamera(), RenderSystem.getProjectionMatrix(), height);
    }

    public static void begin() {
        var client = Minecraft.getInstance();
        if (current != null || client.level == null || client.gameRenderer.isPanoramicMode()) return;
        current = new BloomFrame(client);
    }

    public static @Nullable ProjectedSize projection() {
        return isWorldView() ? current.projection : null;
    }

    private static boolean isWorldView() {
        return current != null && current.level == Minecraft.getInstance().level &&
                !(GTPM.MODS.IRIS.isLoaded() && IrisApi.getInstance().isRenderingShadowPass());
    }

    private boolean enabled() {
        return !failed && options.strength > 0 &&
                (options.sourceMode.visible() || options.sourceMode.extra() && options.extraChannelStrength > 0) &&
                !(GTPM.MODS.IRIS.isLoaded() && IrisApi.getInstance().isShaderPackInUse());
    }

    private boolean matches(RenderState state) {
        return target == Minecraft.getInstance().getMainRenderTarget() && color == target.getColorTextureId() &&
                depth == target.getDepthTextureId() && depth > 0 && width > 0 && height > 0 &&
                width == target.viewWidth && height == target.viewHeight && width == target.width &&
                height == target.height && state.fullViewport(target.frameBufferId, width, height);
    }

    public static VertexConsumer ring(VertexConsumer ordinary) {
        return capture(ordinary, VertexFormat.Mode.TRIANGLE_STRIP);
    }

    public static VertexConsumer overheat() {
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        return capture(buffers.getBuffer(GTRenderTypes.HOT_CABLE), VertexFormat.Mode.QUADS);
    }

    private static VertexConsumer capture(VertexConsumer ordinary, VertexFormat.Mode mode) {
        var frame = current;
        if (frame == null || frame.collected || !frame.options.sourceMode.extra() ||
                frame.options.extraChannelStrength <= 0 || !frame.enabled() || !isWorldView()) {
            return ordinary;
        }
        return DYNAMIC.capture(ordinary, mode);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterBlockEntities(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var client = Minecraft.getInstance();
        if (event.getCamera() != client.gameRenderer.getMainCamera() ||
                event.getLevelRenderer() != client.levelRenderer ||
                (GTPM.MODS.IRIS.isLoaded() && IrisApi.getInstance().isRenderingShadowPass()))
            return;
        var frame = current;
        if (frame != null && frame.collected) return;
        var buffers = client.renderBuffers().bufferSource();
        buffers.endBatch(GTRenderTypes.lightRing());
        OverheatParticles.render(event, projection());
        buffers.endBatch(GTRenderTypes.HOT_CABLE);
        if (frame == null || !frame.enabled() || !isWorldView()) return;

        try (var state = new RenderState()) {
            if (!frame.matches(state)) return;
            if (pipeline == null) pipeline = new BloomPipeline(client.getResourceManager());
            pipeline.collect(frame.target, frame.options, () -> drawEmission(event));
            frame.collected = true;
        } catch (IOException | RuntimeException failure) {
            fail("collecting world emission", failure);
        } finally {
            DYNAMIC.discard();
        }
    }

    private static void drawEmission(RenderLevelStageEvent event) {
        var camera = event.getCamera().getPosition();
        ((LevelRendererAccessor) event.getLevelRenderer()).invokeRenderSectionLayer(GTRenderTypes.bloom(),
                camera.x, camera.y, camera.z, event.getModelViewMatrix(), event.getProjectionMatrix());
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableDepthTest();
        DYNAMIC.draw();
    }

    public static void finish() {
        var frame = current;
        if (frame == null) return;
        boolean ready = frame.collected && frame.enabled() && isWorldView();
        current = null;
        DYNAMIC.discard();
        if (!ready || pipeline == null) return;
        try (var state = new RenderState()) {
            if (frame.matches(state)) pipeline.composite(frame.target, frame.options);
        } catch (RuntimeException failure) {
            fail("compositing before the hand pass", failure);
        }
    }

    private static void fail(String stage, Exception failure) {
        if (!failed) GTPM.LOGGER.error("Bloom disabled until resource reload after failure while {}", stage, failure);
        release();
        failed = true;
    }

    @SubscribeEvent
    public static void configChanged(ClientTickEvent.Post event) {
        boolean enabled = GTPMConfigHolder.INSTANCE.client.bloom.emissiveTexturesHaveBloom;
        if (enabled == automaticEmission) return;
        automaticEmission = enabled;
        // 自动判定发生在区段编译期，开关变化后需要让现有区段重新采集发光面。
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        if (GTPM.MODS.SODIUM.isLoaded()) GTSodiumCompat.rebuildEmission(client.level);
        else client.levelRenderer.allChanged();
    }

    @SubscribeEvent
    public static void endFrame(RenderFrameEvent.Post event) {
        if (current != null) {
            current = null;
            DYNAMIC.discard();
        }
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> release());
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) release();
    }

    @SubscribeEvent
    public static void shutdown(GameShuttingDownEvent event) {
        release();
    }

    private static void release() {
        current = null;
        DYNAMIC.close();
        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
        }
        failed = false;
    }

    /** 只暂存主视图实际提交的顶点，避免跨帧持有机器、粒子或姿态栈。 */
    private static final class DynamicEmission implements AutoCloseable {

        private final ObjectArrayList<MeshData> batches = new ObjectArrayList<>();
        private @Nullable ByteBufferBuilder memory;
        private @Nullable BufferBuilder current;

        private VertexConsumer capture(VertexConsumer ordinary, VertexFormat.Mode mode) {
            // 独立的三角形带必须分批结束，否则相邻聚变环之间会出现连接面。
            finishBatch();
            if (memory == null) memory = new ByteBufferBuilder(16384);
            current = new BufferBuilder(memory, mode, DefaultVertexFormat.POSITION_COLOR);
            return VertexMultiConsumer.create(ordinary, current);
        }

        private void finishBatch() {
            if (current == null) return;
            var mesh = current.build();
            current = null;
            if (mesh != null) batches.add(mesh);
        }

        private void draw() {
            finishBatch();
            if (batches.isEmpty()) return;
            // 与区段发光层使用相同的预乘透明度，保留半透明表面下的发光贡献。
            RenderStateShard.TRANSLUCENT_TRANSPARENCY.setupRenderState();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getRendertypeLightningShader);
            for (var mesh : batches) BufferUploader.drawWithShader(mesh);
            batches.clear();
        }

        private void discard() {
            finishBatch();
            for (var mesh : batches) mesh.close();
            batches.clear();
        }

        @Override
        public void close() {
            discard();
            if (memory != null) {
                memory.close();
                memory = null;
            }
        }
    }
}
