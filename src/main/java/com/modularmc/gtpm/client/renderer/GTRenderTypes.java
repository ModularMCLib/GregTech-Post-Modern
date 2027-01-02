package com.modularmc.gtpm.client.renderer;

import com.modularmc.gtpm.GTPM;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** 机器、线缆和监视器的动态几何，均由当前视图的提交管线绘制。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class GTRenderTypes {

    private static final RenderPipeline CABLE = color("hot_cable", VertexFormat.Mode.QUADS, true);
    private static final RenderPipeline RING = color("light_ring", VertexFormat.Mode.TRIANGLE_STRIP, false);
    private static final RenderPipeline PANEL = color("central_monitor", VertexFormat.Mode.QUADS, false);

    public static final RenderType HOT_CABLE = RenderType.create("gtpm:hot_cable", RenderSetup.builder(CABLE).createRenderSetup());
    private static final RenderType LIGHT_RING = RenderType.create("gtpm:light_ring", RenderSetup.builder(RING).createRenderSetup());
    private static final RenderType MONITOR = RenderType.create("gtpm:central_monitor", RenderSetup.builder(PANEL).createRenderSetup());
    private static final Function<Identifier, RenderType> GUI_TEXTURE = Util.memoize(texture ->
            RenderType.create("gtpm:gui_texture", RenderSetup.builder(RenderPipelines.TEXT)
                    .withTexture("Sampler0", texture).useLightmap().sortOnUpload().createRenderSetup()));

    private GTRenderTypes() {}

    private static RenderPipeline color(String name, VertexFormat.Mode mode, boolean cull) {
        return RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(GTPM.id("pipeline/" + name))
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, mode)
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withCull(cull).build();
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(CABLE);
        event.registerPipeline(RING);
        event.registerPipeline(PANEL);
    }

    public static RenderType lightRing() {
        return LIGHT_RING;
    }

    public static RenderType getMonitor() {
        return MONITOR;
    }

    public static RenderType guiTexture(Identifier texture) {
        return GUI_TEXTURE.apply(texture);
    }
}
