package com.modularmc.gtpm.integration.sodium;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;

public class GTSodiumCompat {

    public static final TerrainRenderPass NORMAL_RENDER_PASS = new TerrainRenderPass(RenderType.cutoutMipped(), false,
            true);
    public static final TerrainRenderPass BLOOM_RENDER_PASS = new TerrainRenderPass(GTRenderTypes.bloom(), false, true);

    /** 在客户端线程重编译已就绪的区段。重建整个渲染器会丢失同一刻到达的方块更新。 */
    public static void rebuildTerrain(ClientLevel level) {
        var renderer = SodiumWorldRenderer.instance();
        int min = level.getMinSection();
        int max = level.getMaxSection() - 1;
        ChunkTracker.forEachChunk(ChunkTrackerHolder.get(level).getReadyChunks(),
                (x, z) -> renderer.scheduleRebuildForChunks(x, min, z, x, max, z, false));
    }
}
