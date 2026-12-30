package com.modularmc.gtpm.client.bloom;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.CollectBloomEvent;
import com.modularmc.gtpm.api.client.bloom.DynamicBloom;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.client.bloom.render.BloomPipeline;
import com.modularmc.gtpm.client.bloom.render.EmissionBatches;
import com.modularmc.gtpm.client.bloom.render.RenderState;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.ProjectedSize;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.config.GTPMConfigHolder.ClientConfigs.BloomOptions;
import com.modularmc.gtpm.core.mixins.client.bloom.LevelRendererAccessor;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

import static org.lwjgl.opengl.GL30C.GL_DRAW_FRAMEBUFFER_BINDING;
import static org.lwjgl.opengl.GL30C.glGetInteger;

/** 主视图从进入世界绘制到 AFTER_LEVEL 分发结束只提交一次。所有操作均在渲染线程执行。 */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
@NullMarked
public final class BloomFrame implements DynamicBloom {

    private enum Phase {
        OPEN,
        DISPATCHING,
        CLOSED,
        READY
    }

    private static final EmissionBatches DYNAMIC = new EmissionBatches();
    private static int viewDepth;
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
    private Phase phase = Phase.OPEN;

    private BloomFrame(Minecraft client) {
        level = client.level;
        target = client.getMainRenderTarget();
        color = target.getColorTextureId();
        depth = target.getDepthTextureId();
        width = target.viewWidth;
        height = target.viewHeight;
        projection = new ProjectedSize(client.gameRenderer.getMainCamera(), RenderSystem.getProjectionMatrix(), height);
    }

    /** 嵌套世界渲染期间暂停外层入口，避免把次级视图的几何写入主视图。 */
    public static void enterView() {
        ++viewDepth;
    }

    public static void leaveView() {
        if (--viewDepth == 0) discardFrame();
    }

    public static void begin() {
        if (viewDepth != 1) return;
        var client = Minecraft.getInstance();
        if (current != null || client.level == null || client.gameRenderer.isPanoramicMode()) return;
        current = new BloomFrame(client);
    }

    public static @Nullable ProjectedSize projection() {
        return isWorldView() ? current.projection : null;
    }

    private static boolean isWorldView() {
        return RenderSystem.isOnRenderThread() && viewDepth == 1 && current != null &&
                current.level == Minecraft.getInstance().level &&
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

    public static DynamicBloom submissions() {
        var frame = current;
        return frame != null && frame.accepting() ? frame : DynamicBloom.INACTIVE;
    }

    private boolean accepting() {
        return (phase == Phase.OPEN || phase == Phase.DISPATCHING) && options.sourceMode.extra() &&
                options.extraChannelStrength > 0 && isWorldView() && enabled() &&
                target == Minecraft.getInstance().getMainRenderTarget();
    }

    @Override
    public @Nullable VertexConsumer emit(EmissionStyle style) {
        if (this != current || !accepting() || glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) != target.frameBufferId) {
            return null;
        }
        try {
            return DYNAMIC.begin(style);
        } catch (RuntimeException failure) {
            fail("preparing dynamic emission", failure);
            return null;
        }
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
        if (viewDepth > 1 || client.gameRenderer.isPanoramicMode() ||
                (frame != null && (frame.phase != Phase.OPEN || !isWorldView())))
            return;

        // 先分发普通渲染事件，再关闭提交窗口。附属模组的代码不会在借用世界深度期间执行。
        if (frame != null) frame.phase = Phase.DISPATCHING;
        try {
            NeoForge.EVENT_BUS.post(new CollectBloomEvent(event, submissions(), projection()));
            if (frame == null || current != frame) return;
            frame.phase = Phase.CLOSED;
            if (!frame.enabled() || !isWorldView()) return;
            try (var state = new RenderState()) {
                if (!frame.matches(state)) return;
                if (pipeline == null) pipeline = new BloomPipeline(client.getResourceManager());
                pipeline.collect(frame.target, frame.options, () -> drawEmission(event), DYNAMIC);
                frame.phase = Phase.READY;
            }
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
    }

    public static void finish() {
        var frame = current;
        if (viewDepth != 1 || frame == null) return;
        boolean ready = frame.phase == Phase.READY && frame.enabled() && isWorldView();
        discardFrame();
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
        discardFrame();
    }

    private static void discardFrame() {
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
}
