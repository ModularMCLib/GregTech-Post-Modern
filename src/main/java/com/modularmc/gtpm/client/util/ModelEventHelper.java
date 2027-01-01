package com.modularmc.gtpm.client.util;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty;
import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.client.model.machine.MachineModel;
import com.modularmc.gtpm.client.renderer.cover.ICoverableRenderer;
import com.modularmc.gtpm.core.mixins.ReloadableResourceManagerAccessor;
import com.modularmc.gtpm.core.mixins.client.ModelBakeryAccessor;
import com.modularmc.gtpm.integration.modernfix.GTModernFixIntegration;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@UtilityClass
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public class ModelEventHelper {

    @ApiStatus.Internal
    public record EventListenerHolder<T>(T listener, boolean removeOnReload) {}

    @ApiStatus.Internal
    public static final List<EventListenerHolder<?>> EVENT_LISTENERS = new ArrayList<>();
    @ApiStatus.Internal
    public static final Map<ResourceLocation, TextureAtlasSprite> CTM_SPRITE_CACHE = new ConcurrentHashMap<>();

    private static volatile Map<ResourceLocation, SurfaceProperty> textureSurfaces = Map.of();

    /** 只读当前图集已声明的固定表面，区段线程不再查找资源或解析元数据。 */
    public static @Nullable SurfaceProperty textureSurface(ResourceLocation sprite) {
        return textureSurfaces.get(sprite);
    }

    private static final Multimap<ResourceLocation, Material> SCRAPED_TEXTURES = HashMultimap.create();
    private static final Object2BooleanMap<ModelResourceLocation> WRAPPED_MODELS = new Object2BooleanOpenHashMap<>();

    @ApiStatus.Internal
    public static void markTextureUsedForModel(ResourceLocation modelLocation, Material material) {
        SCRAPED_TEXTURES.put(modelLocation, material);
    }

    public static void registerAtlasStitchedEventListener(boolean removeOnReload,
                                                          AssetEventListener.AtlasStitched listener) {
        EVENT_LISTENERS.add(new EventListenerHolder<>(listener, removeOnReload));
    }

    public static void registerAtlasStitchedEventListener(boolean removeOnReload, final ResourceLocation atlasLocation,
                                                          final AssetEventListener.AtlasStitched listener) {
        registerAtlasStitchedEventListener(removeOnReload, event -> {
            if (event.getAtlas().location().equals(atlasLocation)) {
                listener.accept(event);
            }
        });
    }

    public static void registerBakeEventListener(boolean removeOnReload,
                                                 AssetEventListener.BakedModelReplacement listener) {
        EVENT_LISTENERS.add(new EventListenerHolder<>(listener, removeOnReload));
    }

    public static void registerAddModelsEventListener(boolean removeOnReload,
                                                      AssetEventListener.RegisterAdditional listener) {
        EVENT_LISTENERS.add(new EventListenerHolder<>(listener, removeOnReload));
    }

    private static final AtomicInteger reloadCounter = new AtomicInteger(0);

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        ((ReloadableResourceManagerAccessor) Minecraft.getInstance().getResourceManager()).getListeners()
                .add(0, (ResourceManagerReloadListener) resourceManager -> {
                    if (reloadCounter.addAndGet(1) > 1) {
                        EVENT_LISTENERS.removeIf(EventListenerHolder::removeOnReload);
                    }

                    CTM_SPRITE_CACHE.clear();
                    WRAPPED_MODELS.clear();
                    SCRAPED_TEXTURES.clear();
                    TextureMetadataHelper.invalidateCaches();
                });
    }

    @SuppressWarnings("unchecked")
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAtlasStitched(TextureAtlasStitchedEvent event) {
        for (var listener : EVENT_LISTENERS) {
            if (!(listener.listener instanceof AssetEventListener<?> assetEventListener)) continue;

            Class<?> eventClass = assetEventListener.eventClass();
            if (eventClass != null && eventClass.isInstance(event)) {
                ((AssetEventListener<TextureAtlasStitchedEvent>) listener.listener).accept(event);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        // don't process baked model replacement here if ModernFix is loaded & dynamic resources is enabled
        if (GTPM.MODS.MODERNFIX.isLoaded() && GTModernFixIntegration.isDynamicResourcesEnabled()) return;

        ModelBakeryAccessor modelBakeryAccessor = (ModelBakeryAccessor) event.getModelBakery();
        for (var entry : event.getModels().entrySet()) {
            BakedModel model = entry.getValue();
            UnbakedModel rootModel = modelBakeryAccessor.gtceu$getTopLevelModels().get(entry.getKey());

            // process all model replacers
            for (var listener : EVENT_LISTENERS) {
                if (!(listener.listener instanceof AssetEventListener.BakedModelReplacement modelReplacement)) continue;
                model = modelReplacement.modifyBakedModel(entry.getKey(), model, rootModel, event.getModelBakery());
            }
            entry.setValue(model);
        }
    }

    @SuppressWarnings("unchecked")
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
        for (var listener : EVENT_LISTENERS) {
            if (!(listener.listener instanceof AssetEventListener<?> assetEventListener)) continue;

            Class<?> eventClass = assetEventListener.eventClass();
            if (eventClass != null && eventClass.isInstance(event)) {
                ((AssetEventListener<ModelEvent.RegisterAdditional>) listener.listener).accept(event);
            }
        }
    }

    // INTERNAL ASSET RELOAD LISTENER REGISTRATION

    @ApiStatus.Internal
    public static void initInternalAssetReloadListeners() {
        registerAtlasStitchedEventListener(false, InventoryMenu.BLOCK_ATLAS, event -> {
            TextureAtlas atlas = event.getAtlas();
            var surfaces = new Object2ObjectOpenHashMap<ResourceLocation, SurfaceProperty>();
            for (ResourceLocation location : atlas.getTextures().keySet()) {
                var sec = TextureMetadataHelper.getMetadataFromRelativeLocation(location);
                sec.ifPresent(section -> {
                    section.surface().ifPresent(surface -> {
                        surfaces.put(location, surface);
                        // 连接图继承基础图的声明，连接图自己的声明优先，不依赖遍历顺序。
                        if (section.connectionTexture() != null) {
                            surfaces.putIfAbsent(section.connectionTexture(), surface);
                        }
                    });
                    if (section.connectionTexture() != null) {
                        TextureAtlasSprite ctmSprite = atlas.getSprite(section.connectionTexture());
                        CTM_SPRITE_CACHE.put(location, ctmSprite);
                    }
                });
            }

            textureSurfaces = surfaces;
            MachineModel.initSprites(atlas);
            ICoverableRenderer.initSprites(atlas);
        });

        // register CTM model wrapper
        ModelEventHelper.registerBakeEventListener(false, (rl, baked, rootModel, modelBakery) -> {
            if (baked.isCustomRenderer()) {
                // Nothing we can add to builtin models
                return baked;
            }
            // do not register automatic CTM for machine models, they handle it themselves
            if (baked instanceof MachineModel) {
                return baked;
            }

            if (baked instanceof CTMBakedModel<?>) {
                return baked;
            }
            ResourceLocation modelId = rl.id();
            ModelBakeryAccessor modelBakeryAccessor = (ModelBakeryAccessor) modelBakery;
            Deque<ResourceLocation> dependencies = new ArrayDeque<>();
            Set<ResourceLocation> seenModels = new HashSet<>();
            dependencies.push(modelId);
            seenModels.add(modelId);

            boolean shouldWrap = WRAPPED_MODELS.getOrDefault(rl, false);
            if (WRAPPED_MODELS.containsKey(rl)) {
                // shortcut if the model's already been checked
                if (shouldWrap) return new CTMBakedModel<>(baked);
                else return baked;
            }
            // Breadth-first loop through dependencies
            // exiting as soon as a CTM texture is found, and skipping duplicates/cycles
            PARENT_LOOP:
            while (!shouldWrap && !dependencies.isEmpty()) {
                ResourceLocation dependencyName = dependencies.pop();
                try {
                    // have to copy because the set is updated during this loop
                    @SuppressWarnings("MismatchedQueryAndUpdateOfCollection")
                    Set<Material> textures = new HashSet<>(SCRAPED_TEXTURES.get(dependencyName));
                    for (Material tex : textures) {
                        var metadata = TextureMetadataHelper.getMetadata(tex);
                        if (metadata.isPresent() && metadata.get().connectionTexture() != null) {
                            // At least one texture has CTM metadata, so we should wrap this model.
                            // Bloom-only metadata shares the same section in this fork and must not trigger CTM.
                            shouldWrap = true;
                            break PARENT_LOOP;
                        }
                    }
                    UnbakedModel unbaked = dependencyName.equals(modelId) ? rootModel :
                            modelBakeryAccessor.gtceu$getModel(dependencyName);
                    if (unbaked == null) continue;
                    // shouldWrap is always false here because of the `break` above
                    for (ResourceLocation newDep : unbaked.getDependencies()) {
                        if (seenModels.add(newDep)) {
                            dependencies.push(newDep);
                        }
                    }
                } catch (Exception e) {
                    GTPM.LOGGER.error("Error loading dependency {} for model {}. Skipping...",
                            dependencyName, rl, e);
                }
            }
            ModelEventHelper.WRAPPED_MODELS.put(rl, shouldWrap);
            if (shouldWrap) {
                return new CTMBakedModel<>(baked);
            }

            return baked;
        });
    }
}
