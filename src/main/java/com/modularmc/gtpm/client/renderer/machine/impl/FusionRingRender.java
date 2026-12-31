package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.CollectBloomEvent;
import com.modularmc.gtpm.api.client.bloom.DynamicBloom;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.LodSelector;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.common.machine.multiblock.electric.FusionReactorMachine;
import com.modularmc.gtpm.integration.iris.IrisBloom;

import com.modularmc.mmclutils.client.render.geometry.MeshPrimitives;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import org.joml.Matrix4f;

import static net.minecraft.util.FastColor.ARGB32.blue;
import static net.minecraft.util.FastColor.ARGB32.green;
import static net.minecraft.util.FastColor.ARGB32.red;

@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public class FusionRingRender extends DynamicRender<FusionReactorMachine, FusionRingRender> {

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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void flushRings(CollectBloomEvent event) {
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch(GTRenderTypes.lightRing());
    }

    @Override
    public DynamicRenderType<FusionReactorMachine, FusionRingRender> getType() {
        return TYPE;
    }

    @Override
    public boolean shouldRender(FusionReactorMachine machine, Vec3 cameraPos) {
        return shouldRenderOffScreen(machine) && super.shouldRender(machine, cameraPos);
    }

    @Override
    public void render(FusionReactorMachine machine, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        var state = machine.getRingState();
        if (state == null || GTPM.MODS.IRIS.isLoaded() && IrisBloom.shadow()) return;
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
        if (level == LodSelector.Level.CULLED || alpha <= 0) return;

        float lerpFactor = Math.abs((Math.abs(machine.getOffsetTimer() % 50) + partialTick) - 25) / 25;
        float r = Mth.lerp(lerpFactor, red(baseColor), 255) / 255f;
        float g = Mth.lerp(lerpFactor, green(baseColor), 255) / 255f;
        float b = Mth.lerp(lerpFactor, blue(baseColor), 255) / 255f;

        float[] vertices = level == LodSelector.Level.FULL ? FULL_RING_VERTICES : REDUCED_RING_VERTICES;
        VertexConsumer ring = DynamicBloom.current().mirror(buffer.getBuffer(GTRenderTypes.lightRing()), EMISSION);
        Matrix4f pose = poseStack.last().pose();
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
        var vertices = new float[ringSegments * (tubeSides + 1) * 6];
        int vertex = 0;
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
