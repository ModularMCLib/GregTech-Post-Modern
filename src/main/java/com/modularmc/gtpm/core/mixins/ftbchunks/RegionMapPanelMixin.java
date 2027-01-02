package com.modularmc.gtpm.core.mixins.ftbchunks;

import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksOptions;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksRenderer;
import com.modularmc.gtpm.integration.map.ftbchunks.veins.fluid.FluidVeinWidget;

import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.RegionMapPanel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RegionMapPanel.class, remap = false)
public abstract class RegionMapPanelMixin extends Panel {

    @Shadow
    @Final
    private LargeMapScreen largeMapScreen;

    @Shadow
    private int regionMinX;

    @Shadow
    private int regionMinZ;

    public RegionMapPanelMixin(Panel panel) {
        super(panel);
    }

    // FTB draws foreground widgets in insertion order and dispatches clicks in reverse. Keep waypoints on top.
    @Inject(method = "addWidgets", at = @At("HEAD"))
    private void gtceu$injectAddWidgets(CallbackInfo ci) {
        if (!GTPMConfigHolder.INSTANCE.compat.minimap.toggle.ftbChunksIntegration) return;
        if (FTBChunksOptions.showLayer("bedrock_fluids")) {
            var panel = (RegionMapPanel) (Object) this;
            for (var icon : FTBChunksRenderer.fluidElements.row(largeMapScreen.currentDimension()).values()) {
                add(new FluidVeinWidget(panel, icon));
            }
        }
    }

    @Inject(method = "alignWidgets", at = @At(value = "TAIL"))
    private void gtceu$injectAlignWidgets(CallbackInfo ci) {
        if (!GTPMConfigHolder.INSTANCE.compat.minimap.toggle.ftbChunksIntegration) return;
        var regionSize = largeMapScreen.getRegionTileSize();
        var chunkSize = regionSize / 32;
        for (var widget : widgets) {
            if (widget instanceof FluidVeinWidget w) {
                var chunkPos = w.getMapIcon().getChunkPos();

                var x = (chunkPos.getRegionX() - regionMinX) * regionSize + chunkPos.getRegionLocalX() * chunkSize;
                var y = (chunkPos.getRegionZ() - regionMinZ) * regionSize + chunkPos.getRegionLocalZ() * chunkSize;
                w.setPosAndSize(x, y, chunkSize, chunkSize);
            }
        }
    }
}
