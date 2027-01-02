package com.modularmc.gtpm.integration.map.ftbchunks;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.integration.map.GroupingMapRenderer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import dev.ftb.mods.ftbchunks.api.client.event.AddMinimapLayerEvent;
import dev.ftb.mods.ftbchunks.api.client.minimap.DefaultRenderLayers;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapRenderContext;
import dev.ftb.mods.ftbchunks.api.neoforge.FTBChunksClientEvent;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import org.joml.Matrix3x2fStack;

public class FTBChunksPlugin {

    private FTBChunksPlugin() {}

    public static void addEventListeners() {
        NeoForge.EVENT_BUS.addListener(FTBChunksClientEvent.MapIcon.class, event -> {
            var data = event.getEventData();
            if (!data.mapType().isWorldIcon() && GroupingMapRenderer.getInstance().doShowLayer("ore_veins")) {
                FTBChunksRenderer.oreElements.row(data.dimension()).values().forEach(data::add);
            }
        });
        NeoForge.EVENT_BUS.addListener(FTBChunksClientEvent.AddMinimapLayer.class, event ->
                event.getEventData().addLayer(GTPM.id("bedrock_fluids"), FTBChunksPlugin::drawFluidLayer,
                        AddMinimapLayerEvent.Order.after(DefaultRenderLayers.TERRAIN)));
    }

    private static void drawFluidLayer(GuiGraphicsExtractor graphics, Matrix3x2fStack pose, MinimapRenderContext ctx) {
        if (!FTBChunksOptions.showLayer("bedrock_fluids")) return;
        var fluids = FTBChunksRenderer.fluidElements.row(ctx.componentContext().mapDimension().dimension);
        if (fluids.isEmpty()) return;

        // The layer origin is the centre of the map. Keep the chunk grid relative to the player at high coordinates.
        var player = ctx.playerPos();
        float scale = ctx.scale() * ctx.zoom();
        float radius = ctx.size() / (2 * scale);
        boolean square = FTBChunksClientConfig.SQUARE_MINIMAP.get();
        int minX = Mth.floor(player.x - radius) >> 4;
        int maxX = Mth.floor(player.x + radius) >> 4;
        int minZ = Mth.floor(player.z - radius) >> 4;
        int maxZ = Mth.floor(player.z + radius) >> 4;
        pose.pushMatrix();
        pose.rotate(ctx.rotation() + Mth.PI);
        pose.scale(scale);
        var context = GUIContext.of(graphics, 0, 0, ctx.deltaTracker().getGameTimeDeltaPartialTick(false));
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                var pos = new ChunkPos(x, z);
                var icon = fluids.get(pos);
                if (icon != null && icon.isEnabled()) {
                    icon.drawMinimap(context, (float) (pos.getMinBlockX() - player.x),
                            (float) (pos.getMinBlockZ() - player.z), radius, square);
                }
            }
        }
        pose.popMatrix();
    }
}
