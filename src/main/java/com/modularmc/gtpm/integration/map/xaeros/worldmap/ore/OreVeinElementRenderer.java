package com.modularmc.gtpm.integration.map.xaeros.worldmap.ore;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconType;
import com.modularmc.gtpm.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.map.GroupingMapRenderer;
import com.modularmc.gtpm.integration.map.layer.builtin.OreRenderLayer;

import com.modularmc.mmclutils.utils.ColorUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import com.mojang.blaze3d.systems.RenderSystem;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.element.render.ElementRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

public class OreVeinElementRenderer extends
                                    ElementRenderer<OreVeinElement, OreVeinElementContext, OreVeinElementRenderer> {

    protected static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("block/stone");

    protected OreVeinElementRenderer(OreVeinElementContext context,
                                     ElementRenderProvider<OreVeinElement, OreVeinElementContext> provider,
                                     ElementReader<OreVeinElement, OreVeinElementContext, OreVeinElementRenderer> reader) {
        super(context, provider, reader);
    }

    @Override
    public boolean shouldBeDimScaled() {
        return false;
    }

    @Override
    public void preRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                          MultiTextureRenderTypeRendererProvider rendererProvider, boolean pre) {
        // Ore icons have no pass-wide setup.
    }

    @Override
    public void postRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                           MultiTextureRenderTypeRendererProvider rendererProvider, boolean pre) {
        // The map owns the render buffers.
    }

    @Override
    public void renderElementShadow(OreVeinElement element, boolean hovered, float optionalScale,
                                    double partialX, double partialY, ElementRenderInfo info, GuiGraphics graphics,
                                    MultiBufferSource.BufferSource buffers,
                                    MultiTextureRenderTypeRendererProvider rendererProvider) {
        // The icon and its border are drawn together in renderElement.
    }

    @Override
    public boolean renderElement(OreVeinElement element, boolean hovered, double optionalDepth, float optionalScale,
                                 double partialX, double partialY, ElementRenderInfo info, GuiGraphics graphics,
                                 MultiBufferSource.BufferSource buffers,
                                 MultiTextureRenderTypeRendererProvider rendererProvider) {
        GeneratedVeinMetadata vein = element.getVein();
        int iconSize = GTPMConfigHolder.INSTANCE.compat.minimap.oreIconSize;

        Material firstMaterial = vein.definition().value().veinGenerator().getAllMaterials().getFirst();
        int materialARGB = firstMaterial.getMaterialARGB();
        float[] colors = ColorUtils.rgb(OreRenderLayer.applyDepletionTint(vein, materialARGB));
        RenderSystem.setShaderColor(1, 1, 1, 1);

        ResourceLocation oreTexture = MaterialIconType.rawOre.getItemTexturePath(firstMaterial.getMaterialIconSet(),
                true);
        if (oreTexture != null) {
            var oreSprite = Minecraft.getInstance()
                    .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(oreTexture);
            graphics.blit(-iconSize / 2, -iconSize / 2, 200, iconSize, iconSize,
                    oreSprite, colors[0], colors[1], colors[2], 1);
        }
        oreTexture = MaterialIconType.rawOre.getItemTexturePath(firstMaterial.getMaterialIconSet(), "secondary", true);
        if (oreTexture != null) {
            int materialSecondaryARGB = firstMaterial.getMaterialSecondaryARGB();
            colors = ColorUtils.rgb(OreRenderLayer.applyDepletionTint(vein, materialSecondaryARGB));
            var oreSprite = Minecraft.getInstance()
                    .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(oreTexture);
            graphics.blit(-iconSize / 2, -iconSize / 2, 200, iconSize, iconSize,
                    oreSprite, colors[0], colors[1], colors[2], 1);
        }

        RenderSystem.setShaderColor(1, 1, 1, 1);
        int borderColor = GTPMConfigHolder.INSTANCE.compat.minimap.getBorderColor(materialARGB | 0xFF000000);
        if ((borderColor & 0xFF000000) != 0) {
            int thickness = iconSize / 16;
            graphics.fill(-iconSize / 2, -iconSize / 2, iconSize, thickness, borderColor);
            graphics.fill(-iconSize / 2, -iconSize / 2 - thickness, iconSize, thickness, borderColor);
            graphics.fill(-iconSize / 2, -iconSize / 2, thickness, iconSize, borderColor);
            graphics.fill(-iconSize / 2 - thickness, -iconSize / 2, thickness, iconSize, borderColor);
        }
        return true;
    }

    @Override
    public boolean shouldRender(ElementRenderLocation location, boolean pre) {
        return GroupingMapRenderer.getInstance().doShowLayer("ore_veins");
    }

    public static final class Builder {

        private Builder() {}

        public OreVeinElementRenderer build() {
            return new OreVeinElementRenderer(new OreVeinElementContext(), new OreVeinElementRenderProvider(),
                    new OreVeinElementReader());
        }

        public static OreVeinElementRenderer.Builder begin() {
            return new OreVeinElementRenderer.Builder();
        }
    }
}
