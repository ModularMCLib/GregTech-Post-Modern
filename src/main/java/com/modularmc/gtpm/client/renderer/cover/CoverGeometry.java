package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Splits static cover meshes from frame-dependent cover displays. */
public final class CoverGeometry {

    private static final double PLATE_OFFSET = 0.005;
    private static TextureAtlasSprite backPlate;

    private CoverGeometry() {}

    public static void initSprites(TextureAtlas atlas) {
        backPlate = atlas.getSprite(GTPM.id("block/material_sets/dull/wire_side"));
        FacadeCoverRenderer.clearItemModelCache();
    }

    /** Called during block entity model data extraction, once per attached cover. */
    public static Map<Direction, BlockState> renderCovers(QuadCollection.Builder output, ICoverable covers,
                                                          BlockPos pos, BlockAndTintGetter level, RandomSource random) {
        var appearances = new EnumMap<Direction, BlockState>(Direction.class);
        double thickness = covers.getCoverPlateThickness();
        for (Direction face : GTUtil.DIRECTIONS) {
            var cover = covers.getCoverAtSide(face);
            if (cover == null) continue;
            var appearance = cover.getAppearance(null, null);
            if (appearance != null) appearances.put(face, appearance);
            var renderer = cover.getCoverRenderer().get();
            if (thickness > 0 && cover.shouldRenderPlate()) {
                var bounds = plate(face, thickness);
                Direction back = face.getOpposite();
                for (var side : GTUtil.DIRECTIONS) {
                    if (!renderer.shouldRenderBackPlateForSide(cover, side)) continue;
                    var quad = ICoverRenderer.face(bounds, side, backPlate, 0);
                    if (side == back) output.addUnculledFace(quad);
                    else output.addCulledFace(side, quad);
                }
            }
            renderer.renderCover(output, cover, pos, level, random);
        }
        return Map.copyOf(appearances);
    }

    private static AABB plate(Direction face, double thickness) {
        double min = thickness + 0.01;
        double max = 1 - min;
        return new AABB(face.getStepX() > 0 ? max : PLATE_OFFSET,
                face.getStepY() > 0 ? max : PLATE_OFFSET,
                face.getStepZ() > 0 ? max : PLATE_OFFSET,
                face.getStepX() < 0 ? min : 1 - PLATE_OFFSET,
                face.getStepY() < 0 ? min : 1 - PLATE_OFFSET,
                face.getStepZ() < 0 ? min : 1 - PLATE_OFFSET);
    }

    /** Capture orientation and the renderer's immutable command before submitting the frame. */
    public static void extractDynamicCovers(MetaMachine machine, float partialTick, List<ModelSubmission> output) {
        var covers = machine.getCoverContainer();
        for (var face : GTUtil.DIRECTIONS) {
            var cover = covers.getCoverAtSide(face);
            if (cover == null) continue;
            var renderer = cover.getDynamicRenderer().get();
            if (renderer == null) continue;
            var submission = renderer.extract(machine, face, partialTick);
            output.add((poses, collector, light, overlay) -> {
                poses.pushPose();
                RenderUtil.moveToFace(poses, .5f, .5f, .5f, face);
                RenderUtil.rotateToFace(poses, face, Direction.NORTH);
                poses.translate(-.5f, -.5f, .01f);
                submission.submit(poses, collector, light, overlay);
                poses.popPose();
            });
        }
    }
}
