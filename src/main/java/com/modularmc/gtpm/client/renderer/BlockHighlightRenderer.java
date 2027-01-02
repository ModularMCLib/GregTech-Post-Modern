package com.modularmc.gtpm.client.renderer;

import com.modularmc.gtpm.api.blockentity.PipeBlockEntity;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.item.PipeBlockItem;
import com.modularmc.gtpm.api.item.tool.GTToolType;
import com.modularmc.gtpm.api.item.tool.GridHighlightTexture;
import com.modularmc.gtpm.api.item.tool.IToolGridHighlight;
import com.modularmc.gtpm.api.item.tool.ToolHelper;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.pipenet.IPipeType;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.data.item.GTItemAbilities;
import com.modularmc.gtpm.common.item.behavior.CoverPlaceBehavior;
import com.modularmc.gtpm.common.item.tool.rotation.CustomBlockRotations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.Nullable;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumMap;
import java.util.Set;
import java.util.function.Function;

import static com.modularmc.mmclutils.utils.MatrixUtils.getRotation;

public class BlockHighlightRenderer {

    public static void extractBlockHighlight(ExtractBlockOutlineRenderStateEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var level = event.getLevel();
        ItemStack held = player.getMainHandItem();
        BlockPos pos = event.getBlockPos();
        BlockState state = event.getBlockState();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        Direction facing = event.getHitResult().getDirection();
        Set<GTToolType> types = ToolHelper.getToolTypes(held);

        if (!types.isEmpty() || (held.isEmpty() && player.isShiftKeyDown())) {
            IToolGridHighlight grid;
            if (blockEntity instanceof IToolGridHighlight highlight) {
                grid = highlight;
            } else if (state.getBlock() instanceof IToolGridHighlight highlight) {
                grid = highlight;
            } else {
                if (!types.contains(GTToolType.WRENCH) && !held.canPerformAction(GTItemAbilities.WRENCH_ROTATE)) return;
                var rotation = CustomBlockRotations.getCustomRotation(state.getBlock());
                if (rotation != null && rotation.showGrid()) {
                    extractGrid(event, side -> rotation.showSideTip(state, side) ?
                            GridHighlightTexture.TOOL_FRONT_FACING_ROTATION : null);
                }
                return;
            }
            if (grid.shouldRenderGrid(player, pos, state, held, types)) {
                extractGrid(event, side -> grid.sideTips(player, pos, state, types, held, side));
            } else {
                var texture = grid.sideTips(player, pos, state, types, held, facing);
                if (texture != null) {
                    event.addCustomRenderer((outline, buffers, pose, translucent, frame) -> {
                        if (outline.isTranslucent() == translucent) {
                            var center = pos.getCenter().subtract(frame.cameraRenderState.pos).toVector3f();
                            pose.pushPose();
                            pose.translate(facing.getStepX() * 0.01f, facing.getStepY() * 0.01f, facing.getStepZ() * 0.01f);
                            RenderUtil.moveToFace(pose, center, facing);
                            RenderUtil.rotateToFace(pose, facing, facing.getAxis() == Direction.Axis.Y ?
                                    Direction.SOUTH : Direction.NORTH);
                            pose.scale(1f / 16, 1f / 16, 1);
                            pose.translate(-8, -8, 0);
                            drawResourceTexture(pose, buffers, texture, 0xffffffff, 4, 4, 8, 8);
                            pose.popPose();
                        }
                        return false;
                    });
                }
            }
            return;
        }

        ICoverable coverable = GTCapabilityHelper.getCoverable(level, pos, facing);
        if (coverable != null && CoverPlaceBehavior.isCoverBehaviorItem(held, coverable::hasAnyCover,
                coverDef -> ICoverable.canPlaceCover(coverDef, coverable))) {
            extractGrid(event, side -> coverable.hasCover(side) ? null : GridHighlightTexture.TOOL_ATTACH_COVER);
        }

        var pipeType = held.getItem() instanceof PipeBlockItem pipeBlockItem ? pipeBlockItem.getBlock().pipeType : null;
        if (pipeType instanceof IPipeType<?> type && blockEntity instanceof PipeBlockEntity<?, ?> pipe &&
                pipe.getPipeType().type().equals(type.type())) {
            extractGrid(event, side -> level.isEmptyBlock(pos.relative(side)) ? pipe.getPipeTexture(true) : null);
        }
    }

    private static void extractGrid(ExtractBlockOutlineRenderStateEvent event,
                                    Function<Direction, @Nullable GridHighlightTexture> texture) {
        // Resolve tool and capability state here. The deferred renderer must not retain the level.
        var textures = new EnumMap<Direction, GridHighlightTexture>(Direction.class);
        for (Direction side : Direction.values()) textures.put(side, texture.apply(side));
        var target = event.getHitResult();
        event.addCustomRenderer((outline, buffers, pose, translucent, frame) -> {
            if (outline.isTranslucent() == translucent) {
                drawGridOverlays(pose, buffers, frame.cameraRenderState.pos, target, textures);
            }
            return false;
        });
    }

    private static void drawGridOverlays(PoseStack poseStack, MultiBufferSource bufferSource, Vec3 cameraPos,
                                         BlockHitResult blockHitResult, EnumMap<Direction, GridHighlightTexture> textures) {
        float pulse = 0.2F + (float) Math.sin((System.currentTimeMillis() % (Mth.PI * 800)) / 800) / 2;
        BlockPos blockPos = blockHitResult.getBlockPos();
        var origin = Vec3.atLowerCornerOf(blockPos).subtract(cameraPos);
        float minX = (float) origin.x;
        float maxX = minX + 1;
        float minY = (float) origin.y;
        float maxY = minY + 1;
        float maxZ = (float) origin.z + 1.01f;
        Direction attachSide = ICoverable.traceCoverSide(blockHitResult);
        Vector3f topRight = new Vector3f(maxX, maxY, maxZ);
        Vector3f bottomRight = new Vector3f(maxX, minY, maxZ);
        Vector3f bottomLeft = new Vector3f(minX, minY, maxZ);
        Vector3f topLeft = new Vector3f(minX, maxY, maxZ);
        Vector3f shiftX = new Vector3f(0.25f, 0, 0);
        Vector3f shiftY = new Vector3f(0, 0.25f, 0);

        Vector3f cubeCenter = origin.add(0.5, 0.5, 0.5).toVector3f();

        topRight.sub(cubeCenter);
        bottomRight.sub(cubeCenter);
        bottomLeft.sub(cubeCenter);
        topLeft.sub(cubeCenter);

        Direction front = blockHitResult.getDirection();
        Direction back = front.getOpposite();
        Direction left = RelativeDirection.LEFT.getActualDirection(front);
        Direction right = RelativeDirection.RIGHT.getActualDirection(front);
        Direction top = RelativeDirection.UP.getActualDirection(front);
        Direction bottom = RelativeDirection.DOWN.getActualDirection(front);

        Quaternionfc rotation = getRotation(Direction.SOUTH, front);
        topRight.rotate(rotation);
        bottomRight.rotate(rotation);
        bottomLeft.rotate(rotation);
        topLeft.rotate(rotation);
        shiftX.rotate(rotation);
        shiftY.rotate(rotation);

        GridHighlightTexture leftBlocked = textures.get(left);
        GridHighlightTexture rightBlocked = textures.get(right);
        GridHighlightTexture topBlocked = textures.get(top);
        GridHighlightTexture bottomBlocked = textures.get(bottom);
        GridHighlightTexture frontBlocked = textures.get(front);
        GridHighlightTexture backBlocked = textures.get(back);

        topRight.add(cubeCenter);
        bottomRight.add(cubeCenter);
        bottomLeft.add(cubeCenter);
        topLeft.add(cubeCenter);

        VertexConsumer buffer = bufferSource.getBuffer(RenderTypes.lines());
        PoseStack.Pose pose = poseStack.last();
        // straight top bottom lines
        drawLine(pose, buffer, pulse, new Vector3f(topRight).sub(shiftX), new Vector3f(bottomRight).sub(shiftX));
        drawLine(pose, buffer, pulse, new Vector3f(bottomLeft).add(shiftX), new Vector3f(topLeft).add(shiftX));
        // straight side to side lines
        drawLine(pose, buffer, pulse, new Vector3f(topLeft).sub(shiftY), new Vector3f(topRight).sub(shiftY));
        drawLine(pose, buffer, pulse, new Vector3f(bottomLeft).add(shiftY), new Vector3f(bottomRight).add(shiftY));

        poseStack.pushPose();
        poseStack.translate(front.getStepX() * 0.01f, front.getStepY() * 0.01f, front.getStepZ() * 0.01f);

        RenderUtil.moveToFace(poseStack, cubeCenter, front);
        RenderUtil.rotateToFace(poseStack, front, Direction.SOUTH);
        poseStack.scale(1f / 16, 1f / 16, 1);
        poseStack.translate(-8, -8, 0);
        poseStack.scale(0.9f, 0.9f, 1);

        if (leftBlocked != null) {
            int color = attachSide == left ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, leftBlocked, color, 0, 6, 4, 4);
        }
        if (topBlocked != null) {
            int color = attachSide == top ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, topBlocked, color, 6, 12, 4, 4);
        }
        if (rightBlocked != null) {
            int color = attachSide == right ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, rightBlocked, color, 12, 6, 4, 4);
        }
        if (bottomBlocked != null) {
            int color = attachSide == bottom ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, bottomBlocked, color, 6, 0, 4, 4);
        }
        if (frontBlocked != null) {
            int color = attachSide == front ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, frontBlocked, color, 6, 6, 4, 4);
        }
        if (backBlocked != null) {
            int color = attachSide == back ? 0xffffffff : 0x44ffffff;
            drawResourceTexture(poseStack, bufferSource, backBlocked, color, 0, 0, 4, 4);
            drawResourceTexture(poseStack, bufferSource, backBlocked, color, 12, 0, 4, 4);
            drawResourceTexture(poseStack, bufferSource, backBlocked, color, 0, 12, 4, 4);
            drawResourceTexture(poseStack, bufferSource, backBlocked, color, 12, 12, 4, 4);
        }

        poseStack.popPose();
    }

    private static void drawLine(PoseStack.Pose pose, VertexConsumer buffer, float pulse, Vector3fc from, Vector3fc to) {
        Vector3f normal = from.sub(to, new Vector3f());

        buffer.addVertex(pose.pose(), from.x(), from.y(), from.z())
                .setColor(pulse, pulse, 1f, 1f)
                .setNormal(pose, normal).setLineWidth(3);
        buffer.addVertex(pose.pose(), to.x(), to.y(), to.z())
                .setColor(pulse, pulse, 1f, 1f)
                .setNormal(pose, normal).setLineWidth(3);
    }

    private static void drawResourceTexture(PoseStack poseStack, MultiBufferSource bufferSource,
                                            GridHighlightTexture texture, int color,
                                            float x, float y, float w, float h) {
        VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.textSeeThrough(texture.imageLocation()));
        var pose = poseStack.last().pose();
        float u0 = texture.offsetX(), v0 = texture.offsetY();
        float u1 = texture.imageWidth(), v1 = texture.imageHeight();
        // spotless:off
        consumer.addVertex(pose, x, y + h, 0).setColor(color).setUv(u0, v0 + v1).setLight(LightCoordsUtil.FULL_BRIGHT);
        consumer.addVertex(pose, x + w, y + h, 0).setColor(color).setUv(u0 + u1, v0 + v1).setLight(LightCoordsUtil.FULL_BRIGHT);
        consumer.addVertex(pose, x + w, y, 0).setColor(color).setUv(u0 + u1, v0).setLight(LightCoordsUtil.FULL_BRIGHT);
        consumer.addVertex(pose, x, y, 0).setColor(color).setUv(u0, v0).setLight(LightCoordsUtil.FULL_BRIGHT);
        // spotless:on
    }
}
