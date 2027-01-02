package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.iris.IrisAlbedo;
import com.modularmc.gtpm.integration.iris.IrisBloom;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** 渲染线程独占纹理与动画。区段编译线程只读取分流开关，不持有图集或旧精灵。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class NormalAtlas {

    private static final int MAX_PENDING = 192;
    private static final int MAX_PENDING_PIXELS = 1024 * 1024;
    private static @Nullable NormalAtlas current;
    private static volatile boolean routing;
    private static volatile @Nullable NormalTiles tiles;
    private static boolean hasNormalLayers;
    private static boolean failed;
    private static float lastStrength;
    private static int width;
    private static int height;
    private static int levels;
    private static long ticks;
    private static boolean supplyIris;

    private record Animation(TextureAtlasSprite sprite, NormalSprite normal) {}

    private final NormalTexture texture;
    private final ObjectArrayList<TextureAtlasSprite> waiting = new ObjectArrayList<>();
    private final ObjectArrayList<TextureAtlasSprite> hidden = new ObjectArrayList<>();
    private final ObjectArrayList<NormalSprite.Preparation> pending = new ObjectArrayList<>();
    private final ObjectArrayList<Animation> animations = new ObjectArrayList<>();
    private final ObjectArrayList<NormalSprite> changes = new ObjectArrayList<>();

    private NormalAtlas(TextureAtlas blocks) {
        for (var sprite : blocks.getTextures().values()) {
            if (!BlockNormals.needsNormals(sprite.contents().name())) continue;
            if (!visible(sprite)) hidden.add(sprite);
            else waiting.add(sprite);
        }
        texture = new NormalTexture(width, height, levels);
    }

    /** 只轮询本图集的任务。限制在途像素副本和每帧提交量，不等待后台线程。 */
    private void prepare(Minecraft client) {
        if (waiting.isEmpty() && pending.isEmpty()) return;
        long pixels = 0;
        for (int i = pending.size() - 1; i >= 0; i--) {
            var job = pending.get(i);
            if (!job.result().isDone()) {
                pixels += job.pixels();
                continue;
            }
            pending.remove(i);
            if (job.result().isCompletedExceptionally()) {
                var error = job.result().exceptionNow();
                if (error instanceof OutOfMemoryError memory) throw memory;
                GTPM.LOGGER.warn("Using flat normals for block texture {}", job.sprite().contents().name(), error);
                continue;
            }
            var normal = job.result().resultNow();
            if (normal.animated()) {
                animations.add(new Animation(job.sprite(), normal));
                if (!visible(job.sprite())) continue;
            }
            if (normal.select(ticks)) changes.add(normal);
        }
        texture.write(changes);

        // 按整张动画条的像素数控制后续提交，允许单张大图超过预算。
        while (!waiting.isEmpty() && pending.size() < MAX_PENDING && pixels < MAX_PENDING_PIXELS) {
            var sprite = waiting.pop();
            try {
                var job = NormalSprite.prepare(sprite, client.getResourceManager());
                pending.add(job);
                pixels += job.pixels();
            } catch (RuntimeException error) {
                GTPM.LOGGER.warn("Could not prepare block texture {}", sprite.contents().name(), error);
            }
        }
    }

    private static boolean visible(TextureAtlasSprite sprite) {
        return !GTPM.MODS.SODIUM.isLoaded() || !GTSodiumCompat.hiddenAnimation(sprite);
    }

    public static boolean contains(TextureAtlasSprite sprite) {
        return routing && BlockNormals.accepts(sprite.contents().name());
    }

    /** 流体没有烘焙面，按当前位置实际使用的静止、流动和侧面覆层贴图选择地形缓冲。 */
    public static boolean contains(FluidState state, BlockAndTintGetter level, BlockPos pos) {
        if (!routing) return false;
        var textures = IClientFluidTypeExtensions.of(state);
        var still = textures.getStillTexture(state, level, pos);
        if (still != null && BlockNormals.accepts(still)) return true;
        var flowing = textures.getFlowingTexture(state, level, pos);
        if (flowing != null && BlockNormals.accepts(flowing)) return true;
        var overlay = textures.getOverlayTexture(state, level, pos);
        return overlay != null && BlockNormals.accepts(overlay);
    }

    /** 光影切换可能发生在帧开始之后，不能把专属地形层绘入光影或阴影目标。 */
    public static boolean drawLayers() {
        return hasNormalLayers && !shaderPackActive();
    }

    private static boolean shaderPackActive() {
        return GTPM.MODS.IRIS.isLoaded() && (IrisBloom.active() || IrisBloom.shadow());
    }

    public static int texture() {
        var atlas = current;
        return atlas == null ? 0 : atlas.texture.id();
    }

    /** 编译线程每个透明网格只读一次。重载时旧表可随在途任务自然释放。 */
    public static @Nullable NormalTiles translucentTiles() {
        return routing ? tiles : null;
    }

    public static void stitched(SpriteLoader.Preparations atlas) {
        release();
        failed = false;
        width = atlas.width();
        height = atlas.height();
        levels = atlas.mipLevel();
        tiles = new NormalTiles(atlas);
        ticks = 0;
        supplyIris = provideNormals();
        routing = enabled();
        hasNormalLayers |= routing;
    }

    public static void cycle() {
        ticks++;
        var atlas = current;
        if (atlas == null) return;
        // 从未可见的动画只保留精灵引用，首次激活才生成像素。重现时按绝对时钟直接选帧。
        for (int i = atlas.hidden.size() - 1; i >= 0; i--) {
            var sprite = atlas.hidden.get(i);
            if (!visible(sprite)) continue;
            atlas.waiting.add(sprite);
            atlas.hidden.set(i, atlas.hidden.getLast());
            atlas.hidden.pop();
        }
        for (int i = 0; i < atlas.animations.size(); i++) {
            var animation = atlas.animations.get(i);
            if (visible(animation.sprite) && animation.normal.select(ticks)) atlas.changes.add(animation.normal);
        }
        try {
            atlas.texture.write(atlas.changes);
        } catch (RuntimeException | OutOfMemoryError error) {
            disable(error);
        }
    }

    private static void disable(Throwable error) {
        failed = true;
        release();
        GTPM.LOGGER.error("Block normal atlas disabled until reload or settings change", error);
    }

    private static boolean provideNormals() {
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        return options.enableNormals && options.provideToIris;
    }

    private static boolean enabled() {
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        return options.enableNormals && options.normalStrength > 0 && !shaderPackActive();
    }

    @SubscribeEvent
    public static void beforeFrame(RenderFrameEvent.Pre event) {
        var client = Minecraft.getInstance();
        if (client.level == null || width == 0) return;
        var options = GTPMConfigHolder.INSTANCE.client.normals;
        boolean enabled = enabled();
        if (!enabled || lastStrength != options.normalStrength || supplyIris != provideNormals()) failed = false;
        lastStrength = options.normalStrength;
        if (supplyIris != provideNormals()) {
            supplyIris = provideNormals();
            if (shaderPackActive()) client.reloadResourcePacks();
        }
        if (GTPM.MODS.IRIS.isLoaded()) IrisAlbedo.update(client, supplyIris && shaderPackActive());

        boolean previous = routing;
        if (!enabled || failed) {
            routing = false;
            if (current != null) release();
        } else {
            try {
                if (current == null) {
                    release();
                    current = new NormalAtlas(client.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS));
                    routing = true;
                    hasNormalLayers = true;
                }
                current.prepare(client);
            } catch (RuntimeException | OutOfMemoryError error) {
                routing = false;
                disable(error);
            }
        }
        if (previous != routing) rebuildTerrain();
    }

    /** 开关或材质标签改变后，在客户端线程重编译现有区段，保留旧网格直到替换完成。 */
    public static void rebuildTerrain() {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        if (GTPM.MODS.SODIUM.isLoaded()) GTSodiumCompat.rebuildTerrain(client.level);
        else if (client.levelRenderer.viewArea != null) {
            for (var section : client.levelRenderer.viewArea.sections) section.setDirty(false);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            if (GTPM.MODS.IRIS.isLoaded()) IrisAlbedo.update(Minecraft.getInstance(), false);
            release();
            hasNormalLayers = false;
            routing = !failed && enabled();
        }
    }

    @SubscribeEvent
    public static void shutdown(GameShuttingDownEvent event) {
        if (GTPM.MODS.IRIS.isLoaded()) IrisAlbedo.clear();
        release();
    }

    public static void clear() {
        if (GTPM.MODS.IRIS.isLoaded()) IrisAlbedo.clear();
        release();
        routing = false;
        tiles = null;
        width = 0;
    }

    private static void release() {
        var atlas = current;
        current = null;
        if (atlas != null) {
            for (var job : atlas.pending) job.result().cancel(false);
            atlas.pending.clear();
            atlas.waiting.clear();
            atlas.hidden.clear();
            atlas.animations.clear();
            atlas.changes.clear();
            atlas.texture.close();
        }
    }
}
