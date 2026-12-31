package com.modularmc.gtpm.integration.sodium;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteContentsExtension;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import org.jspecify.annotations.NullMarked;

@NullMarked
public class GTSodiumCompat {

    public static final TerrainRenderPass NORMAL_RENDER_PASS = new TerrainRenderPass(RenderType.cutoutMipped(), false,
            true);
    // 只作为透明法线程序的缓存键，不注册新地形层，保留 Sodium 的统一透明排序。
    public static final TerrainRenderPass NORMAL_TRANSLUCENT = new TerrainRenderPass(RenderType.translucent(), true,
            false);
    public static final TerrainRenderPass BLOOM_RENDER_PASS = new TerrainRenderPass(GTRenderTypes.bloom(), false, true);

    /** 原版时钟负责未被 Sodium 跟踪的贴图，例如静态漫反射上的手工动画法线。 */
    public static boolean hiddenAnimation(TextureAtlasSprite sprite) {
        return SodiumClientMod.options().performance.animateOnlyVisibleTextures &&
                sprite.contents() instanceof SpriteContentsExtension tracked &&
                tracked.sodium$hasAnimation() && !tracked.sodium$isActive();
    }

    /** 在客户端线程重编译已就绪的区段。重建整个渲染器会丢失同一刻到达的方块更新。 */
    public static void rebuildTerrain(ClientLevel level) {
        var renderer = SodiumWorldRenderer.instance();
        int min = level.getMinSection();
        int max = level.getMaxSection() - 1;
        ChunkTracker.forEachChunk(ChunkTrackerHolder.get(level).getReadyChunks(),
                (x, z) -> renderer.scheduleRebuildForChunks(x, min, z, x, max, z, false));
    }
}
