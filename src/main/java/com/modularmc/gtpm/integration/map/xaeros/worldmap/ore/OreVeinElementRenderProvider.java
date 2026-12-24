package com.modularmc.gtpm.integration.map.xaeros.worldmap.ore;

import com.modularmc.gtpm.integration.map.xaeros.XaerosRenderer;

import xaero.map.WorldMap;
import xaero.map.common.config.option.WorldMapProfiledConfigOptions;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;

import java.util.Iterator;

public class OreVeinElementRenderProvider extends ElementRenderProvider<OreVeinElement, OreVeinElementContext> {

    private Iterator<OreVeinElement> iterator;

    @Override
    public void begin(ElementRenderLocation location, OreVeinElementContext context) {
        if (WorldMap.INSTANCE.getConfigs().getClientConfigManager().getEffective(
                WorldMapProfiledConfigOptions.WAYPOINT_BACKGROUNDS)) {
            this.iterator = XaerosRenderer.oreElements.values()
                    .stream()
                    .map(element -> new OreVeinElement(element.getVein(), element.getName()))
                    .iterator();
            context.worldmapWaypointsScale = WorldMap.INSTANCE.getConfigs().getClientConfigManager()
                    .getEffective(WorldMapProfiledConfigOptions.WAYPOINT_SCALE).floatValue();
        } else {
            this.iterator = null;
        }
    }

    @Override
    public boolean hasNext(ElementRenderLocation location, OreVeinElementContext context) {
        return this.iterator != null && this.iterator.hasNext();
    }

    @Override
    public OreVeinElement getNext(ElementRenderLocation location, OreVeinElementContext context) {
        return this.iterator.next();
    }

    @Override
    public void end(ElementRenderLocation location, OreVeinElementContext context) {
        this.iterator = null;
    }
}
