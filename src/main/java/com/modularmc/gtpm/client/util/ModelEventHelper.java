package com.modularmc.gtpm.client.util;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty;
import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.client.model.ctm.GTTextureMetadata;
import com.modularmc.gtpm.client.model.machine.MachineModel;
import com.modularmc.gtpm.client.renderer.cover.CoverGeometry;
import com.modularmc.gtpm.integration.modernfix.GTModernFixIntegration;

import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterTextureAtlasesEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.function.Consumer;

/** 贴图随图集拼接，模型随本轮烘焙结果替换。区段线程只读一次发布的完整材质表。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class ModelEventHelper {

    private record AtlasMaterials(Map<Identifier, TextureAtlasSprite> connections,
                                  Map<Identifier, SurfaceProperty> surfaces) {}

    private record AtlasListener(Identifier atlas, boolean removeOnReload,
                                 Consumer<TextureAtlasStitchedEvent> callback) {}

    private static final ObjectArrayList<AtlasListener> LISTENERS = new ObjectArrayList<>();
    private static volatile AtlasMaterials materials = new AtlasMaterials(Map.of(), Map.of());

    private ModelEventHelper() {}

    /** 获取当前图集中的连接贴图。没有声明连接规则时返回空。 */
    public static @Nullable TextureAtlasSprite connectionSprite(Identifier sprite) {
        return materials.connections.get(sprite);
    }

    /** 获取当前图集声明的固定材质。未声明的精灵使用方块材质。 */
    public static @Nullable SurfaceProperty textureSurface(Identifier sprite) {
        return materials.surfaces.get(sprite);
    }

    /** 在客户端初始化时注册。临时监听器只接收下一次指定图集的拼接结果。 */
    public static void registerAtlasStitchedEventListener(boolean removeOnReload, Identifier atlas,
                                                          Consumer<TextureAtlasStitchedEvent> listener) {
        LISTENERS.add(new AtlasListener(atlas, removeOnReload, listener));
    }

    @SubscribeEvent
    public static void registerMetadata(RegisterTextureAtlasesEvent event) {
        event.addAdditionalMetadata(AtlasIds.BLOCKS, GTTextureMetadata.SERIALIZER);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAtlasStitched(TextureAtlasStitchedEvent event) {
        var atlas = event.getAtlas();
        if (atlas.location().equals(TextureAtlas.LOCATION_BLOCKS)) {
            publishMaterials(atlas);
            MachineModel.initSprites(atlas);
            CoverGeometry.initSprites(atlas);
        }
        for (var listener : LISTENERS) {
            if (listener.atlas.equals(atlas.location())) listener.callback.accept(event);
        }
        LISTENERS.removeIf(listener -> listener.removeOnReload && listener.atlas.equals(atlas.location()));
    }

    private static void publishMaterials(TextureAtlas atlas) {
        var surfaces = new Object2ObjectOpenHashMap<Identifier, SurfaceProperty>();
        var connections = new Object2ObjectOpenHashMap<Identifier, TextureAtlasSprite>();
        atlas.getTextures().forEach((id, sprite) -> {
            var metadata = sprite.contents().getAdditionalMetadata(GTTextureMetadata.SERIALIZER);
            if (metadata.isEmpty()) return;
            var section = metadata.get();
            var connected = section.connectionTexture();
            if (connected != null) connections.put(id, atlas.getSprite(connected));
            section.surface().ifPresent(surface -> {
                surfaces.put(id, surface);
                // 连接图可继承基础图的材质，自身声明优先，不依赖图集遍历顺序。
                if (connected != null) surfaces.putIfAbsent(connected, surface);
            });
        });
        materials = new AtlasMaterials(connections, surfaces);
    }

    /** ModernFix 延迟烘焙时由单个模型的烘焙回调处理，不能在此处遍历整个动态映射。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        if (GTPM.MODS.MODERNFIX.isLoaded() && GTModernFixIntegration.isDynamicResourcesEnabled()) return;
        event.getBakingResult().blockStateModels().replaceAll(CTMBakedModel::connect);
    }
}
