package com.modularmc.gtpm.integration.iris;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.bloom.render.RenderState;
import com.modularmc.gtpm.config.IrisBloomPolicy;
import com.modularmc.gtpm.core.mixins.iris.IrisRenderingPipelineAccessor;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.function.IntPredicate;

import static org.lwjgl.opengl.GL30C.*;

/** 只从已安装 Iris 的客户端进入。缓存不持有光影包、程序源码、帧缓冲或世界。 */
@NullMarked
public final class IrisBloom {

    private static WeakReference<@Nullable IrisRenderingPipeline> previous = new WeakReference<>(null);
    private static @Nullable ResourceKey<Level> dimension;
    private static @Nullable IrisCapabilities capabilities;
    private static @Nullable IrisBloomPolicy requested;
    private static boolean warned;

    private IrisBloom() {}

    public static boolean shadow() {
        return IrisApi.getInstance().isRenderingShadowPass();
    }

    public static boolean active() {
        return IrisApi.getInstance().isShaderPackInUse();
    }

    public static void invalidate() {
        previous.clear();
        capabilities = null;
        dimension = null;
        requested = null;
        warned = false;
    }

    public static boolean overlay(IrisBloomPolicy policy, ResourceKey<Level> world) {
        if (!(Iris.getPipelineManager().getPipelineNullable() instanceof IrisRenderingPipeline pipeline)) {
            warn("no active Iris rendering pipeline");
            return false;
        }
        if (pipeline != previous.get() || world != dimension || capabilities == null) {
            previous = new WeakReference<>(pipeline);
            dimension = world;
            requested = null;
            warned = false;
            try {
                capabilities = Iris.getCurrentPack()
                        .map(pack -> IrisCapabilities.detect(pack, pack.getProgramSet(Iris.getCurrentDimension())))
                        .orElseGet(() -> new IrisCapabilities(false, false, "no shader pack"));
            } catch (RuntimeException error) {
                GTPM.LOGGER.warn("Could not inspect Iris shader pack {}", Iris.getCurrentPackName(), error);
                capabilities = new IrisCapabilities(false, false, "detection failed");
            }
        }
        var result = capabilities.resolve(policy);
        if (requested != policy) {
            requested = policy;
            GTPM.LOGGER.info("Iris bloom pack={} dimension={} specular={} bloom={} evidence={} policy={} mode={}",
                    Iris.getCurrentPackName(), world.location(), capabilities.specular(), capabilities.bloom(),
                    capabilities.evidence(), policy, result);
        }
        return result == IrisBloomPolicy.OVERLAY;
    }

    /** 此时 Iris 尚未调用 beginTranslucents，预透明深度副本仍可能是上一帧的，必须取正在绘制的深度。 */
    public static boolean collect(RenderState state, int width, int height, IntPredicate draw) {
        var pipeline = previous.get();
        if (pipeline == null || Iris.getPipelineManager().getPipelineNullable() != pipeline ||
                !pipeline.shouldOverrideShaders() || !pipeline.isBeforeTranslucent ||
                !state.fullViewport(width, height)) {
            warn("unexpected world pass, viewport or multisampling");
            return false;
        }
        var targets = ((IrisRenderingPipelineAccessor) pipeline).gtpm$getRenderTargets();
        int depth = targets.getDepthTexture();
        if (targets.getCurrentWidth() != width || targets.getCurrentHeight() != height ||
                depth <= 0 || !glIsTexture(depth)) {
            warn("invalid depth attachment or mismatched resolution");
            return false;
        }
        // 原生帧缓冲绑定绕过了 Iris 对 RenderTarget 的跟踪。暂时标记为离屏，避免它屏蔽发光着色器。
        pipeline.setIsMainBound(false);
        try {
            if (draw.test(depth)) return true;
            warn("incompatible depth attachment");
            return false;
        } finally {
            pipeline.setIsMainBound(true);
        }
    }

    public static boolean inWorld() {
        var pipeline = previous.get();
        return pipeline != null && pipeline.shouldOverrideShaders() && pipeline.isBeforeTranslucent;
    }

    public static boolean finished() {
        var pipeline = previous.get();
        return pipeline != null && Iris.getPipelineManager().getPipelineNullable() == pipeline &&
                !((IrisRenderingPipelineAccessor) pipeline).gtpm$isRenderingWorld() && !shadow();
    }

    public static void warn(String reason) {
        if (warned) return;
        warned = true;
        GTPM.LOGGER.warn("Skipping GTPM overlay for Iris pack {} ({})", Iris.getCurrentPackName(), reason);
    }
}
