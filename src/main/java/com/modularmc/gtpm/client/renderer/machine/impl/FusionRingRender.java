package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.client.bloom.*;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.renderer.lod.LodSelector;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.common.machine.multiblock.electric.FusionReactorMachine;

import com.modularmc.mmclutils.client.render.geometry.MeshPrimitives;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import lombok.RequiredArgsConstructor;
import org.joml.Matrix4f;

import static net.minecraft.util.FastColor.ARGB32.blue;
import static net.minecraft.util.FastColor.ARGB32.green;
import static net.minecraft.util.FastColor.ARGB32.red;

public class FusionRingRender extends DynamicRender<FusionReactorMachine, FusionRingRender> {

    // spotless:off
    public static final MapCodec<FusionRingRender> CODEC = MapCodec.unit(FusionRingRender::new);
    public static final DynamicRenderType<FusionReactorMachine, FusionRingRender> TYPE = new DynamicRenderType<>(FusionRingRender.CODEC);
    // spotless:on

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
        return shouldRenderOffScreen(machine) && super.shouldRender(machine, cameraPos);
    }

    @Override
    public void render(FusionReactorMachine machine, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        if (machine.getRegisteredBloomTicket().isValid() && !machine.isFormed()) {
            machine.getRegisteredBloomTicket().invalidate();
        }
        if (!machine.getRegisteredBloomTicket().isValid() && BloomShaderManager.isBloomActive()) {
            BloomRenderTicket ticket = BloomHandler.registerBloomRender(FusionBloomEffect.SETUP,
                    new FusionBloomEffect(machine), machine);

            machine.setRegisteredBloomTicket(ticket);
        }

        renderLightRing(machine, partialTick, poseStack, buffer.getBuffer(GTRenderTypes.lightRing()));
    }

    @OnlyIn(Dist.CLIENT)
    private void renderLightRing(FusionReactorMachine machine, float partialTick,
                                 PoseStack poseStack, VertexConsumer ring) {
        var state = machine.getRingState();
        if (state == null) return;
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
        var projection = BloomFrame.projection();
        var level = projection == null ? LodSelector.Level.FULL : state.select(projection.radius(
                pos.getX() + (double) centerX, pos.getY() + (double) centerY, pos.getZ() + (double) centerZ,
                RING_BOUND_RADIUS));
        if (level == LodSelector.Level.CULLED || alpha <= 0) return;

        float lerpFactor = Math.abs((Math.abs(machine.getOffsetTimer() % 50) + partialTick) - 25) / 25;
        float r = Mth.lerp(lerpFactor, red(baseColor), 255) / 255f;
        float g = Mth.lerp(lerpFactor, green(baseColor), 255) / 255f;
        float b = Mth.lerp(lerpFactor, blue(baseColor), 255) / 255f;

        float[] vertices = level == LodSelector.Level.FULL ? FULL_RING_VERTICES : REDUCED_RING_VERTICES;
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

    @RequiredArgsConstructor
    private final class FusionBloomEffect implements IBloomEffect {

        private final FusionReactorMachine machine;

        private static final IRenderSetup SETUP = new IRenderSetup() {

            @Override
            @OnlyIn(Dist.CLIENT)
            public BufferBuilder createBuffer() {
                return new BufferBuilder(
                        new ByteBufferBuilder(GTRenderTypes.lightRing().bufferSize()),
                        GTRenderTypes.lightRing().mode(), GTRenderTypes.lightRing().format());
            }

            @Override
            @OnlyIn(Dist.CLIENT)
            public void preDraw(BufferBuilder buffer) {
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
            }

            @Override
            @OnlyIn(Dist.CLIENT)
            public void postDraw(BufferBuilder buffer) {
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            }
        };

        @Override
        public void renderBloomEffect(PoseStack poseStack, BufferBuilder buffer, EffectRenderContext context) {
            BlockPos pos = machine.getBlockPos();

            poseStack.pushPose();
            poseStack.translate(pos.getX(), pos.getY(), pos.getZ());

            FusionRingRender.this.renderLightRing(machine, context.partialTicks(), poseStack, buffer);

            poseStack.popPose();
        }

        @Override
        public boolean shouldRenderBloomEffect(EffectRenderContext context) {
            return FusionRingRender.this.shouldRenderOffScreen(machine) &&
                    context.frustum().isVisible(FusionRingRender.this.getRenderBoundingBox(machine));
        }
    }
}
