package com.modularmc.gtpm.integration.map.xaeros;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconType;
import com.modularmc.gtpm.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.modularmc.gtpm.api.gui.misc.ProspectorMode;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.map.GenericMapRenderer;
import com.modularmc.gtpm.integration.map.layer.builtin.OreRenderLayer;
import com.modularmc.gtpm.integration.map.xaeros.minimap.ore.OreVeinElement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import xaero.lib.client.graphics.util.ImmediateRenderUtil;

public class XaerosRenderer extends GenericMapRenderer {

    public static final Table<ResourceKey<Level>, String, OreVeinElement> oreElements = HashBasedTable.create();
    public static final Table<ResourceKey<Level>, ChunkPos, ProspectorMode.FluidInfo> fluidElements = HashBasedTable
            .create();

    public XaerosRenderer() {
        super();
    }

    @Override
    public boolean addMarker(String name, String id, ResourceKey<Level> dim, ChunkPos pos,
                             ProspectorMode.FluidInfo fluid) {
        fluidElements.put(dim, pos, fluid);
        return true;
    }

    @Override
    public boolean addMarker(String name, ResourceKey<Level> dim, GeneratedVeinMetadata vein, String id) {
        oreElements.put(dim, id, new OreVeinElement(vein, name));
        return true;
    }

    /** Draws at the current map element origin. Only the world map uses the secondary material overlay. */
    public static void drawOreIcon(PoseStack pose, GeneratedVeinMetadata vein, Material material, boolean worldMap) {
        var config = GTPMConfigHolder.INSTANCE.compat.minimap;
        int size = config.oreIconSize;
        int start = -size / 2;
        int end = start + size;
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS);
        var primary = MaterialIconType.rawOre.getItemTexturePath(material.getMaterialIconSet(), true);
        int color = material.getMaterialARGB();

        // Xaero's element blit hardcodes white vertices. Submit tinted atlas quads in its current render pass.
        var pipeline = RenderPipelines.GUI_TEXTURED;
        var vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, pipeline.getVertexFormat());
        addLayer(vertices, pose, atlas.getSprite(primary), start, end, OreRenderLayer.applyDepletionTint(vein, color));
        if (worldMap) {
            var secondary = MaterialIconType.rawOre.getItemTexturePath(material.getMaterialIconSet(), "secondary", true);
            if (secondary != null) {
                addLayer(vertices, pose, atlas.getSprite(secondary), start, end,
                        OreRenderLayer.applyDepletionTint(vein, material.getMaterialSecondaryARGB()));
            }
        }
        ImmediateRenderUtil.drawImmediateMeshData(vertices.buildOrThrow(), pipeline,
                new RenderSetup.TextureAndSampler(atlas.getTextureView(), atlas.getSampler()));

        int border = config.getBorderColor(ARGB.opaque(color));
        int thickness = size / 16;
        if (ARGB.alpha(border) == 0 || thickness == 0) return;
        ImmediateRenderUtil.coloredRectangle(pose, start, start - thickness, end, start, border);
        ImmediateRenderUtil.coloredRectangle(pose, start, end, end, end + thickness, border);
        ImmediateRenderUtil.coloredRectangle(pose, start - thickness, start, start, end, border);
        ImmediateRenderUtil.coloredRectangle(pose, end, start, end + thickness, end, border);
    }

    private static void addLayer(VertexConsumer vertices, PoseStack pose, TextureAtlasSprite sprite, int start, int end,
                                 int tint) {
        var matrix = pose.last().pose();
        int color = ARGB.opaque(tint);
        vertices.addVertex(matrix, start, end, 0).setColor(color).setUv(sprite.getU0(), sprite.getV0());
        vertices.addVertex(matrix, end, end, 0).setColor(color).setUv(sprite.getU1(), sprite.getV0());
        vertices.addVertex(matrix, end, start, 0).setColor(color).setUv(sprite.getU1(), sprite.getV1());
        vertices.addVertex(matrix, start, start, 0).setColor(color).setUv(sprite.getU0(), sprite.getV1());
    }

    @Override
    public boolean removeMarker(ResourceKey<Level> dim, String id) {
        OreVeinElement marker = oreElements.remove(dim, id);
        return marker != null;
    }

    @Override
    public boolean doShowLayer(String name) {
        return XaerosMapPlugin.getOptionValue(name);
    }

    @Override
    public void setLayerActive(String name, boolean active) {
        XaerosMapPlugin.toggleOption(name, active);
    }

    @Override
    public void clear() {
        oreElements.clear();
        fluidElements.clear();
    }
}
