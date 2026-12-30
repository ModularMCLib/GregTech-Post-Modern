package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.iris.IrisBloom;
import com.modularmc.gtpm.integration.sodium.GTSodiumCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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

import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Arrays;

import static org.lwjgl.opengl.GL13C.*;

/** 渲染线程独占纹理与动画。区段编译线程只读取分流开关，不持有图集或旧精灵。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class NormalAtlas {

    private static @Nullable NormalAtlas current;
    private static volatile boolean routing;
    private static boolean hasNormalLayers;
    private static boolean failed;
    private static float lastStrength;
    private static int width;
    private static int height;
    private static int levels;
    private static long ticks;
    private static boolean supplyIris;

    private final int texture;
    private final ObjectArrayList<NormalSprite> animations = new ObjectArrayList<>();

    private NormalAtlas(TextureAtlas blocks) {
        texture = TextureUtil.generateTextureId();
        try {
            upload(() -> {
                TextureUtil.prepareImage(texture, levels, width, height);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER,
                        levels > 0 ? GL_NEAREST_MIPMAP_LINEAR : GL_NEAREST);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
                // 分行初始化，避免为大型整合包再分配一张完整的 CPU 图集。
                int[] flat = new int[width * Math.min(64, height)];
                Arrays.fill(flat, NormalMap.FLAT);
                for (int level = 0; level <= levels; level++) {
                    int h = height >> level;
                    for (int y = 0; y < h; y += 64) {
                        glTexSubImage2D(GL_TEXTURE_2D, level, 0, y, width >> level, Math.min(64, h - y),
                                GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV, flat);
                    }
                }
                var resources = Minecraft.getInstance().getResourceManager();
                for (var sprite : blocks.getTextures().values()) {
                    var id = sprite.contents().name();
                    if (!BlockNormals.accepts(id)) continue;
                    try {
                        var normal = NormalSprite.load(sprite, resources, levels);
                        if (normal.upload(ticks)) animations.add(normal);
                    } catch (IOException | IllegalArgumentException | JsonParseException | ArithmeticException error) {
                        GTPM.LOGGER.warn("Using flat normals for invalid block texture {}", id, error);
                    }
                }
            });
        } catch (RuntimeException | Error failure) {
            TextureUtil.releaseTextureId(texture);
            throw failure;
        }
    }

    private void upload(Runnable write) {
        int unit = GlStateManager._getActiveTexture() - GL_TEXTURE0;
        int bound = Math.max(0, GlStateManager.TEXTURES[unit].binding);
        int row = glGetInteger(GL_UNPACK_ROW_LENGTH);
        int x = glGetInteger(GL_UNPACK_SKIP_PIXELS);
        int y = glGetInteger(GL_UNPACK_SKIP_ROWS);
        int alignment = glGetInteger(GL_UNPACK_ALIGNMENT);
        try {
            GlStateManager._bindTexture(texture);
            glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            write.run();
        } finally {
            glPixelStorei(GL_UNPACK_ROW_LENGTH, row);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, x);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, y);
            glPixelStorei(GL_UNPACK_ALIGNMENT, alignment);
            GlStateManager._bindTexture(bound);
        }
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
        return atlas == null ? 0 : atlas.texture;
    }

    public static void stitched(int atlasWidth, int atlasHeight, int mipLevel) {
        release();
        failed = false;
        width = atlasWidth;
        height = atlasHeight;
        levels = mipLevel;
        ticks = 0;
        supplyIris = provideNormals();
        routing = enabled();
        hasNormalLayers |= routing;
    }

    public static void cycle() {
        ticks++;
        var atlas = current;
        if (atlas != null && !atlas.animations.isEmpty()) {
            atlas.upload(() -> {
                for (var sprite : atlas.animations) sprite.tick();
            });
        }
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

        boolean previous = routing;
        if (!enabled) {
            routing = false;
            release();
        } else if (current == null && !failed) {
            try {
                release();
                current = new NormalAtlas(client.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS));
                routing = true;
                hasNormalLayers = true;
            } catch (RuntimeException error) {
                routing = false;
                failed = true;
                GTPM.LOGGER.error("Block normal atlas disabled until reload or settings change", error);
            }
        }
        if (previous != routing) {
            // 不清空旧缓冲。重编译期间专属层仍绘制已有网格，缺少图集时使用普通地形程序。
            if (GTPM.MODS.SODIUM.isLoaded()) GTSodiumCompat.rebuildTerrain(client.level);
            else if (client.levelRenderer.viewArea != null) {
                for (var section : client.levelRenderer.viewArea.sections) section.setDirty(false);
            }
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            release();
            hasNormalLayers = false;
            routing = !failed && enabled();
        }
    }

    @SubscribeEvent
    public static void shutdown(GameShuttingDownEvent event) {
        release();
    }

    public static void clear() {
        release();
        routing = false;
        width = 0;
    }

    private static void release() {
        var atlas = current;
        current = null;
        if (atlas != null) {
            atlas.animations.clear();
            TextureUtil.releaseTextureId(atlas.texture);
        }
    }
}
