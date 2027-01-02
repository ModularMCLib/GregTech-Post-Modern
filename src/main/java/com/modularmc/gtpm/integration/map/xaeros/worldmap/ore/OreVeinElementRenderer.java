package com.modularmc.gtpm.integration.map.xaeros.worldmap.ore;

import com.modularmc.gtpm.integration.map.GroupingMapRenderer;
import com.modularmc.gtpm.integration.map.xaeros.XaerosRenderer;

import net.minecraft.client.renderer.MultiBufferSource;

import xaero.map.element.MapElementGraphics;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.element.render.ElementRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

public class OreVeinElementRenderer extends
                                    ElementRenderer<OreVeinElement, OreVeinElementContext, OreVeinElementRenderer> {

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
                                    double partialX, double partialY, ElementRenderInfo info, MapElementGraphics graphics,
                                    MultiBufferSource.BufferSource buffers,
                                    MultiTextureRenderTypeRendererProvider rendererProvider) {
        // The icon and its border are drawn together in renderElement.
    }

    @Override
    public boolean renderElement(OreVeinElement element, boolean hovered, double optionalDepth, float optionalScale,
                                 double partialX, double partialY, ElementRenderInfo info, MapElementGraphics graphics,
                                 MultiBufferSource.BufferSource buffers,
                                 MultiTextureRenderTypeRendererProvider rendererProvider) {
        XaerosRenderer.drawOreIcon(graphics.pose(), element.getVein(), element.getFirstMaterial(), true);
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
