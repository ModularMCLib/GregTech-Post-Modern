package com.modularmc.gtpm.client;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.cosmetics.event.RegisterGTCapesEvent;
import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu;
import com.modularmc.gtpm.api.gui.factory.UIRegistry;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.client.gui.GTElementRenderers;
import com.modularmc.gtpm.client.gui.GTMachineContainerScreen;
import com.modularmc.gtpm.client.model.BasicUnbakedModel;
import com.modularmc.gtpm.client.model.ItemBakedModel;
import com.modularmc.gtpm.client.model.item.FacadeUnbakedModel;
import com.modularmc.gtpm.client.model.item.GTItemProperty;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.client.model.machine.MachineModelLoader;
import com.modularmc.gtpm.client.model.pipe.PipeModel;
import com.modularmc.gtpm.client.model.pipe.PipeModelLoader;
import com.modularmc.gtpm.client.particle.HazardParticle;
import com.modularmc.gtpm.client.particle.MufflerParticle;
import com.modularmc.gtpm.client.renderer.MultiblockInWorldRenderer;
import com.modularmc.gtpm.client.renderer.block.MaterialBlockRenderer;
import com.modularmc.gtpm.client.renderer.block.OreBlockRenderer;
import com.modularmc.gtpm.client.renderer.block.SurfaceRockRenderer;
import com.modularmc.gtpm.client.renderer.item.ArmorItemRenderer;
import com.modularmc.gtpm.client.renderer.item.TagPrefixItemRenderer;
import com.modularmc.gtpm.client.renderer.item.ToolItemRenderer;
import com.modularmc.gtpm.client.renderer.item.decorator.GTComponentItemDecorator;
import com.modularmc.gtpm.client.renderer.item.decorator.GTLampItemOverlayRenderer;
import com.modularmc.gtpm.client.renderer.item.decorator.GTTankItemFluidPreview;
import com.modularmc.gtpm.client.renderer.item.decorator.GTToolBarRenderer;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderManager;
import com.modularmc.gtpm.client.renderer.machine.impl.*;
import com.modularmc.gtpm.client.renderer.machine.impl.BoilerMultiPartRender;
import com.modularmc.gtpm.client.tooltip.ClientTipLine;
import com.modularmc.gtpm.client.tooltip.TooltipLayout;
import com.modularmc.gtpm.common.CommonEventListener;
import com.modularmc.gtpm.common.data.GTEntityTypes;
import com.modularmc.gtpm.common.data.GTMaterialBlocks;
import com.modularmc.gtpm.common.data.GTParticleTypes;
import com.modularmc.gtpm.common.data.models.GTModels;
import com.modularmc.gtpm.common.item.DrumMachineItem;
import com.modularmc.gtpm.common.item.LampBlockItem;
import com.modularmc.gtpm.common.item.QuantumTankMachineItem;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.data.model.builder.PipeModelBuilder;
import com.modularmc.gtpm.data.pack.event.RegisterDynamicResourcesEvent;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;
import com.modularmc.gtpm.integration.map.ClientCacheManager;
import com.modularmc.gtpm.integration.map.cache.client.GTClientCache;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksPlugin;
import com.modularmc.gtpm.integration.map.layer.Layers;
import com.modularmc.gtpm.integration.map.layer.builtin.FluidRenderLayer;
import com.modularmc.gtpm.integration.map.layer.builtin.OreRenderLayer;
import com.modularmc.gtpm.utils.data.RuntimeBlockstateProvider;
import com.modularmc.gtpm.utils.input.SyncedKeyMapping;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.object.boat.BoatModel;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

public class ClientProxy {

    private static final ModelLayerLocation RUBBER_BOAT = new ModelLayerLocation(GTPM.id("boat/rubber"), "main");
    private static final ModelLayerLocation RUBBER_CHEST_BOAT = new ModelLayerLocation(GTPM.id("chest_boat/rubber"), "main");
    private static final ModelLayerLocation TREATED_WOOD_BOAT = new ModelLayerLocation(GTPM.id("boat/treated_wood"), "main");
    private static final ModelLayerLocation TREATED_WOOD_CHEST_BOAT = new ModelLayerLocation(GTPM.id("chest_boat/treated_wood"), "main");

    @SubscribeEvent
    public static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(TooltipLayout.Row.class, ClientTipLine::new);
    }

    public static void init(IEventBus modBus) {
        modBus.register(ClientProxy.class);
        if (!GTPM.isDataGen()) {
            ClientCacheManager.registerClientCache(GTClientCache.instance, GTPM.MOD_ID);
            Layers.registerLayer(OreRenderLayer::new, "ore_veins");
            Layers.registerLayer(FluidRenderLayer::new, "bedrock_fluids");
            CommonEventListener.registerCapes(new RegisterGTCapesEvent());
        }
        initializeDynamicRenders();
        StructurePatternRegistry.addReloadListener(MultiblockInWorldRenderer::cleanPreview);
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.<ModularUIContainerMenu, ModularUIContainerScreen>register(UIRegistry.MENU.get(),
                (menu, inventory, title) -> menu instanceof GTMachineUIContainerMenu machineMenu ?
                        new GTMachineContainerScreen(machineMenu, inventory, title) :
                        new ModularUIContainerScreen(menu, inventory, title));
    }

    @SubscribeEvent
    public static void onRegisterBoatLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RUBBER_BOAT, BoatModel::createBoatModel);
        event.registerLayerDefinition(RUBBER_CHEST_BOAT, BoatModel::createChestBoatModel);
        event.registerLayerDefinition(TREATED_WOOD_BOAT, BoatModel::createBoatModel);
        event.registerLayerDefinition(TREATED_WOOD_CHEST_BOAT, BoatModel::createChestBoatModel);
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GTEntityTypes.RUBBER_BOAT.get(), ctx -> new BoatRenderer(ctx, RUBBER_BOAT));
        event.registerEntityRenderer(GTEntityTypes.RUBBER_CHEST_BOAT.get(), ctx -> new BoatRenderer(ctx, RUBBER_CHEST_BOAT));
        event.registerEntityRenderer(GTEntityTypes.TREATED_WOOD_BOAT.get(), ctx -> new BoatRenderer(ctx, TREATED_WOOD_BOAT));
        event.registerEntityRenderer(GTEntityTypes.TREATED_WOOD_CHEST_BOAT.get(), ctx -> new BoatRenderer(ctx, TREATED_WOOD_CHEST_BOAT));
        event.registerEntityRenderer(GTEntityTypes.DYNAMITE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(GTEntityTypes.POWDERBARREL.get(), TntRenderer::new);
        event.registerEntityRenderer(GTEntityTypes.INDUSTRIAL_TNT.get(), TntRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof IComponentItem) {
                event.register(item, GTComponentItemDecorator.INSTANCE);
            }
            if (item instanceof IGTTool) {
                event.register(item, GTToolBarRenderer.INSTANCE);
            }
            if (item instanceof LampBlockItem) {
                event.register(item, GTLampItemOverlayRenderer.INSTANCE);
            }
            if (item instanceof DrumMachineItem) {
                event.register(item, GTTankItemFluidPreview.DRUM);
            }
            if (item instanceof QuantumTankMachineItem) {
                event.register(item, GTTankItemFluidPreview.QUANTUM_TANK);
            }
        }
    }

    @SubscribeEvent
    public static void registerKeyBindings(RegisterKeyMappingsEvent event) {
        SyncedKeyMapping.onRegisterKeyBinds(event);
    }

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiLayersEvent event) {
        event.registerAboveAll(GTPM.id("hud"), new HudGuiOverlay());
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(GTParticleTypes.HAZARD_PARTICLE.get(), HazardParticle.Provider::new);
        event.registerSpriteSet(GTParticleTypes.MUFFLER_PARTICLE.get(), MufflerParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MachineUIStyles.init();
            GTElementRenderers.register();
        });
        if (GTPMConfigHolder.INSTANCE.compat.minimap.toggle.ftbChunksIntegration &&
                GTPM.isModLoaded(GTValues.MODID_FTB_CHUNKS)) {
            FTBChunksPlugin.addEventListeners();
        }
    }

    private static void initializeDynamicRenders() {
        DynamicRenderManager.register(GTPM.id("quantum_tank_fluid"), QuantumTankFluidRender.TYPE);
        DynamicRenderManager.register(GTPM.id("quantum_chest_item"), QuantumChestItemRender.TYPE);

        DynamicRenderManager.register(GTPM.id("fusion_ring"), FusionRingRender.TYPE);
        DynamicRenderManager.register(GTPM.id("boiler_multi_parts"), BoilerMultiPartRender.TYPE);

        DynamicRenderManager.register(GTPM.id("fluid_area"), FluidAreaRender.TYPE);
        DynamicRenderManager.register(GTPM.id("growing_plant"), GrowingPlantRender.TYPE);

        DynamicRenderManager.register(GTPM.id("central_monitor"), CentralMonitorRender.TYPE);
    }

    @SubscribeEvent
    public static void registerBlockStateModels(RegisterBlockStateModels event) {
        event.registerModel(GTPM.id("dynamic"), BasicUnbakedModel.CODEC);
    }

    @SubscribeEvent
    public static void registerItemModels(RegisterItemModelsEvent event) {
        event.register(GTPM.id("machine"), ItemBakedModel.Unbaked.CODEC);
        event.register(GTPM.id("facade"), FacadeUnbakedModel.Item.CODEC);
    }

    @SubscribeEvent
    public static void registerItemTints(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(GTPM.id("item_tint"), GTItemTintSource.CODEC);
    }

    @SubscribeEvent
    public static void registerItemProperties(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(GTPM.id("item_property"), GTItemProperty.CODEC);
    }

    @SubscribeEvent
    public static void registerModelLoaders(ModelEvent.RegisterLoaders event) {
        event.register(MachineModelLoader.ID, MachineModelLoader.INSTANCE);
        event.register(PipeModelLoader.ID, PipeModelLoader.INSTANCE);
        event.register(GTPM.id("facade"), FacadeUnbakedModel.Loader.INSTANCE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preRegisterDynamicAssets(RegisterDynamicResourcesEvent event) {
        PipeModel.DYNAMIC_MODELS.clear();
    }

    @SubscribeEvent
    public static void registerDynamicAssets(RegisterDynamicResourcesEvent event) {
        // regenerate all pipe models in case their textures changed
        // cables may do this, others too if something's removed
        for (var block : GTMaterialBlocks.CABLE_BLOCKS.values()) {
            if (block == null) continue;
            block.get().createPipeModel(RuntimeBlockstateProvider.INSTANCE).dynamicModel();
        }
        for (var block : GTMaterialBlocks.FLUID_PIPE_BLOCKS.values()) {
            if (block == null) continue;
            block.get().createPipeModel(RuntimeBlockstateProvider.INSTANCE).dynamicModel();
        }
        for (var block : GTMaterialBlocks.ITEM_PIPE_BLOCKS.values()) {
            if (block == null) continue;
            block.get().createPipeModel(RuntimeBlockstateProvider.INSTANCE).dynamicModel();
        }

        MaterialBlockRenderer.reinitModels();
        TagPrefixItemRenderer.reinitModels();
        OreBlockRenderer.reinitModels();
        ToolItemRenderer.reinitModels();
        ArmorItemRenderer.reinitModels();
        SurfaceRockRenderer.reinitModels();
        GTModels.registerMaterialFluidModels();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void postRegisterDynamicAssets(RegisterDynamicResourcesEvent event) {
        // do this last so addons can easily add new variants to the registered model set
        PipeModel.initDynamicModels();

        RuntimeBlockstateProvider.INSTANCE.run();
        PipeModelBuilder.clearRestrictorModelCache();
    }
}
