package com.modularmc.gtpm.client.renderer.block;

import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.client.render.geometry.VertexWriters;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.Fluid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.modularmc.gtpm.client.util.RenderUtil.*;

/** Immutable fluid layer configuration shared by all the baked orientations of a machine. */
public record FluidBlockRenderer(float offsetX, float offsetY, float offsetZ, float offsetFace,
                                 boolean overwriteLight, int light) {

    public static final MapCodec<FluidBlockRenderer> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("offset_x", 0f).forGetter(FluidBlockRenderer::offsetX),
            Codec.FLOAT.optionalFieldOf("offset_y", 0f).forGetter(FluidBlockRenderer::offsetY),
            Codec.FLOAT.optionalFieldOf("offset_z", 0f).forGetter(FluidBlockRenderer::offsetZ),
            Codec.FLOAT.optionalFieldOf("offset_face", 0f).forGetter(FluidBlockRenderer::offsetFace),
            Codec.BOOL.optionalFieldOf("overwrite_light", false).forGetter(FluidBlockRenderer::overwriteLight),
            Codec.intRange(0, LightEngine.MAX_LEVEL).optionalFieldOf("block_light", 0)
                    .forGetter(layer -> LightCoordsUtil.block(layer.light)),
            Codec.intRange(0, LightEngine.MAX_LEVEL).optionalFieldOf("sky_light", 0)
                    .forGetter(layer -> LightCoordsUtil.sky(layer.light))
    ).apply(instance, (x, y, z, face, forced, block, sky) ->
            new FluidBlockRenderer(x, y, z, face, forced, LightCoordsUtil.pack(block, sky))));

    private Vector3f[] transformVertices(Vector3fc[] vertices, Direction face) {
        float x = offsetX, y = offsetY, z = offsetZ;
        switch (face.getAxis()) {
            case X -> x += offsetFace;
            case Y -> y += offsetFace;
            case Z -> z += offsetFace;
        }

        var newVertices = new Vector3f[vertices.length];
        for (int i = 0; i < vertices.length; i++) {
            newVertices[i] = RenderUtil.transformVertex(vertices[i], face, x, y, z);
        }
        return newVertices;
    }

    /** Build only the external faces of a connected volume. */
    public ModelSubmission extractBlocks(Set<BlockPos> offsets, Fluid fluid, BlockPos origin, BlockAndTintGetter level) {
        var faces = new EnumMap<Direction, Collection<BlockPos>>(Direction.class);
        for (var pos : offsets) {
            for (var direction : GTUtil.DIRECTIONS) {
                if (!offsets.contains(pos.relative(direction))) {
                    faces.computeIfAbsent(direction, key -> new ObjectArrayList<>()).add(pos);
                }
            }
        }
        return extract(faces, fluid, origin, level);
    }

    /** Resolve sprite, tint and per-block light before the level can change under a queued draw. */
    public ModelSubmission extract(Map<Direction, Collection<BlockPos>> faces, Fluid fluid,
                                   BlockPos origin, BlockAndTintGetter level) {
        var state = fluid.defaultFluidState();
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state);
        var type = model.layer().translucent() ? Sheets.translucentBlockSheet() : Sheets.cutoutBlockSheet();
        var sprite = model.stillMaterial().sprite();
        float u0 = sprite.getU0(), v0 = sprite.getV0(), u1 = sprite.getU1(), v1 = sprite.getV1();
        var tint = model.fluidTintSource();
        var block = state.createLegacyBlock();
        var planes = new ObjectArrayList<Plane>(faces.size());
        faces.forEach((face, offsets) -> {
            var direction = face.getAxis().isVertical() ? face : face.getOpposite();
            var cells = new ObjectArrayList<Cell>(offsets.size());
            for (var offset : offsets) {
                var pos = origin.offset(offset);
                int color = tint == null ? -1 : tint.colorInWorld(state, block, level, pos);
                int light = overwriteLight ? this.light :
                        LevelRenderer.getLightCoords(LevelRenderer.BrightnessGetter.DEFAULT, level, block, pos);
                cells.add(new Cell(offset.immutable(), color, light));
            }
            planes.add(new Plane(transformVertices(getVertices(direction), direction), getNormal(direction), cells));
        });
        return (pose, collector, light, overlay) -> collector.submitCustomGeometry(pose, type, (matrix, buffer) -> {
            var local = matrix.copy();
            for (var plane : planes) {
                for (var cell : plane.cells) {
                    local.pose().set(matrix.pose()).translate(cell.offset.getX(), cell.offset.getY(), cell.offset.getZ());
                    plane.draw(local, buffer, u0, u1, v0, v1, cell.color, overlay, cell.light);
                }
            }
        });
    }

    private record Cell(BlockPos offset, int color, int light) {}

    private record Plane(Vector3f[] vertices, Vector3fc normal, List<Cell> cells) {

        private void draw(PoseStack.Pose pose, VertexConsumer consumer, float u0, float u1, float v0, float v1,
                          int color, int overlay, int light) {
            VertexWriters.vertex(consumer, pose, vertices[0], color, u0, v1, overlay, light, normal);
            VertexWriters.vertex(consumer, pose, vertices[1], color, u0, v0, overlay, light, normal);
            VertexWriters.vertex(consumer, pose, vertices[2], color, u1, v0, overlay, light, normal);
            VertexWriters.vertex(consumer, pose, vertices[3], color, u1, v1, overlay, light, normal);
        }
    }

    public static final class Builder {

        private float x, y, z, face;
        private boolean forced;
        private int light;

        private Builder() {}

        public static Builder create() {
            return new Builder();
        }

        public Builder setFaceOffset(float offset) {
            face = offset;
            return this;
        }

        public Builder setOffset(Vector3f offset) {
            return setOffset(offset.x, offset.y, offset.z);
        }

        public Builder setOffset(float offsetX, float offsetY, float offsetZ) {
            x = offsetX;
            y = offsetY;
            z = offsetZ;
            return this;
        }

        public Builder setForcedLight(int light) {
            this.light = light;
            forced = true;
            return this;
        }

        public Builder setForcedLight(int block, int sky) {
            return setForcedLight(LightCoordsUtil.pack(block, sky));
        }

        public FluidBlockRenderer getRenderer() {
            return new FluidBlockRenderer(x, y, z, face, forced, light);
        }
    }
}
