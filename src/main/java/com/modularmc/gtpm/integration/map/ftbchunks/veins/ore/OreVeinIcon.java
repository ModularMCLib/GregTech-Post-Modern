package com.modularmc.gtpm.integration.map.ftbchunks.veins.ore;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconSet;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconType;
import com.modularmc.gtpm.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksOptions;
import com.modularmc.gtpm.integration.map.layer.builtin.OreRenderLayer;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.WaypointType;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import org.jspecify.annotations.NonNull;

import java.util.List;

@TransPrefix(valuePrefix = "button.gtpm")
@VariantEnUS(id = "mark_as_depleted.name", value = "Mark as Depleted")
@VariantZhCN(id = "mark_as_depleted.name", value = "标记为枯竭")
@VariantEnUS(id = "clear_depleted.name", value = "Clear Depleted Mark")
@VariantZhCN(id = "clear_depleted.name", value = "取消枯竭标记")
@VariantEnUS(id = "toggle_waypoint.name", value = "Toggle Waypoint")
@VariantZhCN(id = "toggle_waypoint.name", value = "切换路径点")
public class OreVeinIcon implements MapIcon {

    protected final GeneratedVeinMetadata veinMetadata;
    protected String name = null;

    public OreVeinIcon(GeneratedVeinMetadata veinMetadata) {
        this.veinMetadata = veinMetadata;
    }

    @Override
    public double getIconScale(MapType mapType) {
        return mapType.isLargeMap() ? (double) GTPMConfigHolder.INSTANCE.compat.minimap.oreIconSize / 8 :
                MapIcon.super.getIconScale(mapType);
    }

    public boolean isEnabled() {
        return FTBChunksOptions.showLayer("ore_veins") &&
                !(veinMetadata.depleted() && FTBChunksOptions.hideDepleted());
    }

    public String getName() {
        return name == null ? name = OreRenderLayer.getName(veinMetadata).getString() : name;
    }

    public @NonNull Material getMaterial() {
        return OreRenderLayer.getMaterial(veinMetadata);
    }

    @Override
    public Vec3 getPos(float v) {
        return veinMetadata.center().getCenter();
    }

    @Override
    public boolean onMousePressed(BaseScreen baseScreen, MouseButton mouseButton) {
        if (!isEnabled() || !(baseScreen instanceof LargeMapScreen largeMapScreen)) {
            return false;
        }
        if (mouseButton.isLeft()) {
            toggleWaypoint(largeMapScreen);
            return true;
        } else if (mouseButton.isRight()) {
            openContextMenu(largeMapScreen);
            return true;
        }
        return false;
    }

    private void openContextMenu(LargeMapScreen screen) {
        var title = Component.literal(getName());
        if (veinMetadata.depleted()) {
            title.append(" (").append(Component.translatable("gtpm.minimap.ore_vein.depleted")).append(")");
        }
        var markDepleted = new ContextMenuItem(
                Component.translatable(OreRenderLayer.getDepletionActionKey(veinMetadata)),
                Icons.REMOVE,
                b -> veinMetadata.depleted(!veinMetadata.depleted()));
        var material = getMaterial();
        var color = material.isNull() ? Color4I.rgba(0xFFFFFFFF) : Color4I.rgba(material.getMaterialARGB());
        var waypointIcon = WaypointType.DEFAULT.getIcon().withColor(color);
        var toggleWaypoint = new ContextMenuItem(Component.translatable("button.gtpm.toggle_waypoint.name"),
                waypointIcon,
                b -> toggleWaypoint(screen));
        var contextMenu = List.of(
                ContextMenuItem.title(title),
                ContextMenuItem.SEPARATOR,
                markDepleted,
                toggleWaypoint);
        screen.openContextMenu(contextMenu);
    }

    public void toggleWaypoint(LargeMapScreen screen) {
        FTBChunksAPI.clientApi().getWaypointManager(screen.currentDimension()).ifPresent(manager -> {
            if (!manager.removeWaypointAt(veinMetadata.center())) {
                var material = getMaterial();
                var color = material.isNull() ? 0xFFFFFFFF : material.getMaterialARGB();
                manager.addWaypointAt(veinMetadata.center(), getName()).setColor(color).setHidden(false);
            }
            screen.refreshWidgets();
        });
    }

    @Override
    public boolean onKeyPressed(BaseScreen baseScreen, Key key) {
        if (!isEnabled()) {
            return false;
        }

        if (key.is(InputConstants.KEY_DELETE)) {
            veinMetadata.depleted(!veinMetadata.depleted());
            return true;
        }
        return false;
    }

    @Override
    public void addTooltip(TooltipList list) {
        if (!isEnabled()) {
            return;
        }

        OreRenderLayer.getTooltip(getName(), veinMetadata).forEach(list::add);
    }

    @Override
    public void draw(MapType mapType, GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean outsideVisibleArea,
                     int iconAlpha) {
        if (outsideVisibleArea || !isEnabled()) {
            return;
        }

        var iconSize = GTPMConfigHolder.INSTANCE.compat.minimap.oreIconSize;
        var material = getMaterial();
        var color = material.isNull() ? 0xFFFFFFFF : material.getMaterialARGB();
        var iconSet = material.isNull() ? MaterialIconSet.METALLIC : material.getMaterialIconSet();
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS);
        var oreTexture = MaterialIconType.rawOre.getItemTexturePath(iconSet, true);
        if (oreTexture != null) {
            int tint = ARGB.color(iconAlpha, OreRenderLayer.applyDepletionTint(veinMetadata, color));
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, atlas.getSprite(oreTexture), x, y, w, h, tint);
        }
        var secondary = MaterialIconType.rawOre.getItemTexturePath(iconSet, "secondary", true);
        if (secondary != null) {
            var secondaryColor = material.isNull() ? 0xFFFFFFFF : material.getMaterialSecondaryARGB();
            int tint = ARGB.color(iconAlpha, OreRenderLayer.applyDepletionTint(veinMetadata, secondaryColor));
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, atlas.getSprite(secondary), x, y, w, h, tint);
        }

        var borderColor = GTPMConfigHolder.INSTANCE.compat.minimap.getBorderColor(color | 0xFF000000);
        if ((borderColor & 0xFF000000) != 0) {
            // FTB draws minimap icons in a unit square. Express their border in the configured pixel grid.
            if (mapType.isMinimap()) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(x, y);
                graphics.pose().scale((float) w / iconSize, (float) h / iconSize);
                x = y = 0;
                w = h = iconSize;
            }
            var thickness = iconSize / 16;
            graphics.fill(x, y + h, x + w, y + h + thickness, borderColor);
            graphics.fill(x, y - thickness, x + w, y, borderColor);
            graphics.fill(x + w, y, x + w + thickness, y + h, borderColor);
            graphics.fill(x - thickness, y, x, y + h, borderColor);
            if (mapType.isMinimap()) graphics.pose().popMatrix();
        }
    }
}
