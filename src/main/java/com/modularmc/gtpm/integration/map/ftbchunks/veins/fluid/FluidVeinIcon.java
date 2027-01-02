package com.modularmc.gtpm.integration.map.ftbchunks.veins.fluid;

import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.gui.misc.ProspectorMode;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksOptions;
import com.modularmc.gtpm.integration.map.layer.builtin.FluidRenderLayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.utils.FluidHelperClient;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import lombok.Getter;

public class FluidVeinIcon implements MapIcon {

    @Getter
    private final ChunkPos chunkPos;
    @Getter
    private final ProspectorMode.FluidInfo fluidInfo;
    private final FluidStack fluid;

    public FluidVeinIcon(ChunkPos chunkPos, ProspectorMode.FluidInfo fluidInfo) {
        this.chunkPos = chunkPos;
        this.fluidInfo = fluidInfo;
        this.fluid = new FluidStack(fluidInfo.fluid(), 1);
    }

    public boolean isEnabled() {
        return FTBChunksOptions.showLayer("bedrock_fluids") &&
                (fluidInfo.left() > 0 || !FTBChunksOptions.hideDepleted());
    }

    public String getName() {
        return FluidRenderLayer.getName(fluidInfo).getString();
    }

    public int getColor() {
        var material = ChemicalHelper.getMaterial(fluidInfo.fluid());
        return material.isNull() ? FluidHelperClient.getColor(fluid) : material.getMaterialARGB();
    }

    @Override
    public Vec3 getPos(float v) {
        return getMiddleBlock().getCenter();
    }

    public BlockPos getMiddleBlock() {
        return chunkPos.getBlockAt(7, 70, 7);
    }

    @Override
    public boolean onMousePressed(BaseScreen baseScreen, MouseButton mouseButton) {
        if (!(baseScreen instanceof LargeMapScreen screen)) return false;

        FTBChunksAPI.clientApi().getWaypointManager(screen.currentDimension()).ifPresent(manager -> {
            var pos = getMiddleBlock();
            if (manager.getAllWaypoints().stream().noneMatch(waypoint -> waypoint.getPos().equals(pos))) {
                manager.addWaypointAt(pos, getName()).setColor(getColor()).setHidden(false);
                screen.refreshWidgets();
            }
        });
        return true;
    }

    @Override
    public void addTooltip(TooltipList list) {
        FluidRenderLayer.getTooltip(fluidInfo).forEach(list::add);
    }

    @Override
    public boolean onKeyPressed(BaseScreen baseScreen, Key key) {
        return false;
    }

    public void drawMinimap(GUIContext context, float x, float y, float radius, boolean square) {
        var sprite = FluidHelperClient.getStillMaterial(fluid).sprite();
        int tint = ARGB.color(200, getColor());
        float top = Math.max(y, -radius);
        float bottom = Math.min(y + 16, radius);
        float farX = Math.abs(x + 8) + 8;
        float farY = Math.abs(y + 8) + 8;
        // Only split tiles crossing the circular edge. Interior tiles and the square map use a single quad.
        boolean clipCircle = !square && farX * farX + farY * farY > radius * radius;
        float step = clipCircle ? 1 : 16;
        for (float row = top; row < bottom; row += step) {
            float end = Math.min(row + step, bottom);
            float middle = (row + end) * 0.5F;
            float limit = clipCircle ? Mth.sqrt(radius * radius - middle * middle) : radius;
            float left = Math.max(x, -limit);
            float right = Math.min(x + 16, limit);
            if (left >= right) continue;
            context.blit(RenderPipelines.GUI_TEXTURED, sprite.atlasLocation(), left, row, right - left, end - row,
                    sprite.getU((left - x) / 16), sprite.getV((row - y) / 16),
                    sprite.getU((right - x) / 16), sprite.getV((end - y) / 16), tint);
        }
    }

    @Override
    public void draw(MapType mapType, GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean outsideVisibleArea,
                     int iconAlpha) {
        var sprite = FluidHelperClient.getStillMaterial(fluid).sprite();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h, ARGB.color(iconAlpha, getColor()));
    }
}
