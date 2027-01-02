package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.DynamicBloom;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.LodSelector;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.common.machine.multiblock.electric.FusionReactorMachine;
import com.modularmc.gtpm.integration.iris.IrisBloom;

import com.modularmc.mmclutils.client.render.geometry.MeshPrimitives;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import static net.minecraft.util.ARGB.blue;
import static net.minecraft.util.ARGB.green;
import static net.minecraft.util.ARGB.red;

public class FusionRingRender extends DynamicRender<FusionReactorMachine, FusionRingRender>
        implements IMachineRendererModel<FusionReactorMachine> {

    // spotless:off
    public static final MapCodec<FusionRingRender> CODEC = MapCodec.unit(FusionRingRender::new);
    public static final DynamicRenderType<FusionReactorMachine, FusionRingRender> TYPE = new DynamicRenderType<>(FusionRingRender.CODEC);
    // spotless:on

    private static final EmissionStyle EMISSION = new EmissionStyle(VertexFormat.Mode.TRIANGLE_STRIP, false);
    private static final float TUBE_RADIUS = 0.2f;
    private static final float RING_RADIUS = 6;
    private static final float RING_BOUND_RADIUS = RING_RADIUS + TUBE_RADIUS;
    private static final float[] FULL_RING_VERTICES = buildRingVertices(20, 10);
    private static final float[] REDUCED_RING_VERTICES = buildRingVertices(12, 6);

    public FusionRingRender() {}

    @Override
    public DynamicRenderType<FusionReactorMachine, FusionRingRender> getType() {
        return TYPE;
    }

    @Override
    public boolean shouldRender(FusionReactorMachine machine, Vec3 cameraPos) {
        return shouldRenderOffScreen(machine) && IMachineRendererModel.super.shouldRender(machine, cameraPos);
    }

    @Override
    public @Nullable ModelSubmission extract(FusionReactorMachine machine, float partialTick) {
        var state = machine.getRingState();
        if (state == null || GTPM.MODS.IRIS.isLoaded() && IrisBloom.shadow()) return null;
        float alpha = state.alpha(partialTick);
        int baseColor = state.getColor();
        Direction front = machine.getFrontFacing();
        Direction upwards = machine.getUpwardsFacing();
        boolean flipped = machine.isFlipped();
        Direction back = RelativeDirection.BACK.getRelative(front, upwards, flipped);
        Direction.Axis axis = RelativeDirection.UP.getRelative(front, upwards, flipped).getAxis();

        float centerX = back.getStepX() * 7 + 0.5f;
        float centerY = back.getStepY() * 7 + 0.5f;
        float centerZ = back.getStepZ() * 7 + 0.5f;
        // 环心位于控制器后方七格，选档和绘制使用相同的偏移。
        var pos = machine.getBlockPos();
        var projection = DynamicBloom.projection();
        var level = projection == null ? LodSelector.Level.FULL : state.select(projection.radius(
                pos.getX() + (double) centerX, pos.getY() + (double) centerY, pos.getZ() + (double) centerZ,
                RING_BOUND_RADIUS));
        if (level == LodSelector.Level.CULLED || alpha <= 0) return null;

        float lerpFactor = Math.abs((Math.abs(machine.getOffsetTimer() % 50) + partialTick) - 25) / 25;
        float r = Mth.lerp(lerpFactor, red(baseColor), 255) / 255f;
        float g = Mth.lerp(lerpFactor, green(baseColor), 255) / 255f;
        float b = Mth.lerp(lerpFactor, blue(baseColor), 255) / 255f;

        float[] vertices = level == LodSelector.Level.FULL ? FULL_RING_VERTICES : REDUCED_RING_VERTICES;
        return (poses, collector, light, overlay) -> {
            // 透明几何的回调晚于不透明深度采集。提交时先把同一姿态写入独立发光通道。
            var emission = DynamicBloom.current().emit(EMISSION);
            if (emission != null) {
                drawRing(poses.last().pose(), emission, vertices, axis, centerX, centerY, centerZ, r, g, b, alpha);
            }
            collector.submitCustomGeometry(poses, GTRenderTypes.lightRing(),
                    (pose, buffer) -> drawRing(pose.pose(), buffer, vertices, axis, centerX, centerY, centerZ,
                            r, g, b, alpha));
        };
    }

    private static void drawRing(Matrix4f pose, VertexConsumer ring, float[] vertices, Direction.Axis axis,
                                 float centerX, float centerY, float centerZ, float r, float g, float b, float alpha) {
        for (int i = 0; i < vertices.length; i += 3) {
            float x = vertices[i];
            float y = vertices[i + 1];
            float z = vertices[i + 2];
            switch (axis) {
                case X -> ring.addVertex(pose, centerX + y, centerY + x, centerZ + z).setColor(r, g, b, alpha);
                case Y -> ring.addVertex(pose, centerX + x, centerY + y, centerZ + z).setColor(r, g, b, alpha);
                case Z -> ring.addVertex(pose, centerX + z, centerY + x, centerZ + y).setColor(r, g, b, alpha);
            }
        }
    }

    private static float[] buildRingVertices(int ringSegments, int tubeSides) {
        var ring = sampleCircle(1, ringSegments);
        var tube = sampleCircle(TUBE_RADIUS, tubeSides);
        // CustomFeatureRenderer 将同一渲染类型的所有环写入同一条带，首尾重复顶点切断环间连接。
        var vertices = new float[ringSegments * (tubeSides + 1) * 6 + 6];
        int vertex = 3;
        for (int edge = 0; edge < ring.size(); edge += 4) {
            for (int side = 0; side <= tubeSides; side++) {
                int tubeEnd = side % tubeSides * 4 + 2;
                float radius = RING_RADIUS + tube.getFloat(tubeEnd);
                float height = tube.getFloat(tubeEnd + 1);
                for (int point = edge; point < edge + 4; point += 2) {
                    vertices[vertex++] = ring.getFloat(point + 1) * radius;
                    vertices[vertex++] = height;
                    vertices[vertex++] = ring.getFloat(point) * radius;
                }
            }
        }
        System.arraycopy(vertices, 3, vertices, 0, 3);
        System.arraycopy(vertices, vertex - 3, vertices, vertex, 3);
        return vertices;
    }

    private static FloatArrayList sampleCircle(float radius, int segments) {
        var points = new FloatArrayList(segments * 4);
        MeshPrimitives.circle(Direction.Axis.Z, radius, segments, (x, y, z) -> {
            points.add(x);
            points.add(y);
        });
        return points;
    }

    @Override
    public boolean shouldRenderOffScreen(FusionReactorMachine machine) {
        return machine.isFormed() && machine.getRingState() != null;
    }

    @Override
    public AABB getRenderBoundingBox(FusionReactorMachine machine) {
        return new AABB(machine.getBlockPos()).inflate(getViewDistance() / 2.0D);
    }
}
