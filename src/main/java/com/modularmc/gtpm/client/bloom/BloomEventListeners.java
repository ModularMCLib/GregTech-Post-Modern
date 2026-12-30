package com.modularmc.gtpm.client.bloom;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterNamedRenderTypesEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import lombok.experimental.UtilityClass;

@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
@UtilityClass
public class BloomEventListeners {

    @SubscribeEvent
    public static void afterParticlesRendered(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;

        BloomRenderer.renderBloomInput(event.getCamera(), event.getPoseStack(), event.getFrustum(),
                event.getModelViewMatrix(), event.getProjectionMatrix(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false), event.getLevelRenderer(),
                Minecraft.getInstance().getProfiler());
    }

    @SubscribeEvent
    public static void onRenderTick(RenderFrameEvent.Pre event) {
        if (Minecraft.getInstance().level == null) return;
        if (!BloomShaderManager.isBloomActive()) return;

        BloomShaderManager.BLOOM_TARGET.clear(Minecraft.ON_OSX);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        BloomShaderManager.updateShaderAvailability(event);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        BloomHandler.invalidateLevelData(event.getLevel());
    }

    // Merge into parent class in 1.21, event listener discovery is smarter there
    @EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
    @UtilityClass
    public static class ModBus {

        @SubscribeEvent
        public static void registerNamedRenderTypes(RegisterNamedRenderTypesEvent event) {
            RenderType block, entity;
            if (BloomShaderManager.isBloomAvailable()) {
                block = GTRenderTypes.bloom();
                entity = GTRenderTypes.entityBloomBlockSheet();
            } else {
                block = RenderType.cutoutMipped();
                entity = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
            }
            event.register(GTPM.id("bloom"), block, entity);
        }
    }
}
