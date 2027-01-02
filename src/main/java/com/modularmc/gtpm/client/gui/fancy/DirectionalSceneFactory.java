package com.modularmc.gtpm.client.gui.fancy;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTSceneElement;
import com.modularmc.gtpm.api.gui.fancy.DirectionalFaceClickTracker;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.DirectionalAutoOutputMachine;

import com.lowdragmc.lowdraglib2.client.scene.SceneRenderContext;
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;
import com.lowdragmc.lowdraglib2.client.utils.RenderUtils;
import com.lowdragmc.lowdraglib2.editor.ui.sceneeditor.sceneobject.utils.TransformGizmo;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;
import com.lowdragmc.lowdraglib2.utils.virtuallevel.TrackedDummyWorld;
import com.lowdragmc.lowdraglib2.utils.virtuallevel.WrappedBlockAndTintGetter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiPredicate;

/**
 * Client-only construction and interaction adapter for LDLib2 directional scenes.
 */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class DirectionalSceneFactory {

    private static final int ITEM_AUTO_OUTPUT_COLOR = 0xffff6e0f;
    private static final int ITEM_OUTPUT_COLOR = 0x8fff6e0f;
    private static final int FLUID_AUTO_OUTPUT_COLOR = 0xff00b4ff;
    private static final int FLUID_OUTPUT_COLOR = 0x8f00b4ff;

    private DirectionalSceneFactory() {}

    /**
     * Attaches a directional machine scene with optional auto-output overlays to a common-side placeholder element.
     */
    public static void attachScene(UIElement sceneContainer, MetaMachine machine,
                                   @Nullable DirectionalAutoOutputMachine output, int width, int height,
                                   BiPredicate<Direction, Integer> faceClickHandler) {
        BlockPos machinePos = machine.getBlockPos();
        DirectionalScene scene = new DirectionalScene(machinePos, faceClickHandler);
        scene.createScene(machine.getLevel())
                .setRenderSelect(false)
                .setRenderedCore(List.of(machinePos), null);

        WorldSceneRenderer renderer = scene.getRenderer();
        if (renderer == null) {
            throw new IllegalStateException("LDLib2 directional scene did not create a renderer.");
        }
        // Only the machine is selectable. Neighbours provide visual context and can obscure the depth sample.
        renderer.setOnLookingAt(null);
        List<BlockPos> adjacentPositions = getAdjacentPositions(machinePos);
        TrackedDummyWorld dummyWorld = scene.getDummyWorld();
        if (dummyWorld == null) {
            throw new IllegalStateException("LDLib2 directional scene did not create a tracked world.");
        }
        dummyWorld.setBlockFilter(pos -> pos.equals(machinePos) || adjacentPositions.contains(pos));
        DirectionalNeighbors.attach(renderer, adjacentPositions);
        if (output != null) {
            scene.setOverlay(context -> renderOutputs(context, machinePos, output));
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            throw new IllegalStateException("LDLib2 directional scene requires the client player.");
        }
        var playerRotation = player.getRotationVector();
        scene.setCameraYawAndPitch(playerRotation.y - 90, playerRotation.x);
        sceneContainer.addChild(UITemplate.setBounds(scene, 0, 0, width, height));
    }

    private static List<BlockPos> getAdjacentPositions(BlockPos pos) {
        return List.of(pos.above(), pos.below(), pos.north(), pos.south(), pos.east(), pos.west());
    }

    private static void renderOutputs(SceneRenderContext context, BlockPos machinePos, DirectionalAutoOutputMachine output) {
        renderItemOutput(context, machinePos, output);
        renderFluidOutput(context, machinePos, output);
    }

    private static void renderItemOutput(SceneRenderContext context, BlockPos machinePos,
                                         DirectionalAutoOutputMachine output) {
        Direction outputDirection = output.getItemOutputDirection();
        if (outputDirection == null) {
            return;
        }
        int color = output.isAutoOutputItems() ? ITEM_AUTO_OUTPUT_COLOR : ITEM_OUTPUT_COLOR;
        drawFacingBorder(context, machinePos, outputDirection, color, 1);
    }

    private static void renderFluidOutput(SceneRenderContext context, BlockPos machinePos,
                                          DirectionalAutoOutputMachine output) {
        Direction outputDirection = output.getFluidOutputDirection();
        if (outputDirection == null) {
            return;
        }
        int color = output.isAutoOutputFluids() ? FLUID_AUTO_OUTPUT_COLOR : FLUID_OUTPUT_COLOR;
        drawFacingBorder(context, machinePos, outputDirection, color, 2);
    }

    // LDLib2 draws selection at the edge. Leave a one-pixel gap before each output ring.
    private static void drawFacingBorder(SceneRenderContext context, BlockPos pos, Direction face, int color, int ring) {
        var pose = context.poseStack();
        pose.pushPose();
        RenderUtils.moveToFace(pose, pos.getX(), pos.getY(), pos.getZ(), face);
        RenderUtils.rotateToFace(pose, face, null);
        pose.scale(1f / 16, 1f / 16, 1);
        pose.translate(-8, -8, 0);
        var vertices = context.bufferSource().getBuffer(TransformGizmo.POSITION_COLOR_NO_DEPTH);
        var matrix = pose.last().pose();
        int start = 2 * ring;
        int end = 16 - start;
        strip(vertices, matrix, color, start, start, end, start + 1);
        strip(vertices, matrix, color, start, end - 1, end, end);
        strip(vertices, matrix, color, start, start + 1, start + 1, end - 1);
        strip(vertices, matrix, color, end - 1, start + 1, end, end - 1);
        pose.popPose();
    }

    private static void strip(VertexConsumer vertices, Matrix4f matrix, int color, int x0, int y0, int x1, int y1) {
        vertices.addVertex(matrix, x0, y0, 0).setColor(color);
        vertices.addVertex(matrix, x0, y1, 0).setColor(color);
        vertices.addVertex(matrix, x1, y1, 0).setColor(color);
        vertices.addVertex(matrix, x0, y0, 0).setColor(color);
        vertices.addVertex(matrix, x1, y1, 0).setColor(color);
        vertices.addVertex(matrix, x1, y0, 0).setColor(color);
    }

    @SubscribeEvent
    public static void registerPipeline(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(DirectionalNeighbors.PIPELINE);
    }

    /** Draws the six neighboring blocks additively without changing the machine's own scene pipeline. */
    @NullMarked
    private static final class DirectionalNeighbors {

        private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.BLOCK_SNIPPET)
                .withLocation(GTPM.id("pipeline/directional_neighbors"))
                .withShaderDefine("ALPHA_CUTOUT", 0.01f)
                .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                .build();

        private final RenderType renderType;
        private final List<BlockPos> positions;
        private final WrappedBlockAndTintGetter region;

        private DirectionalNeighbors(WorldSceneRenderer renderer, List<BlockPos> positions) {
            var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            renderType = RenderType.create("gtpm_directional_neighbors",
                    RenderSetup.builder(PIPELINE).useLightmap().withTexture("Sampler0", atlas.location())
                            .createRenderSetup());
            this.positions = positions;
            this.region = new WrappedBlockAndTintGetter(renderer.world);
        }

        private static void attach(WorldSceneRenderer renderer, List<BlockPos> positions) {
            var neighbors = new DirectionalNeighbors(renderer, positions);
            renderer.setAfterBuiltinSubmit(neighbors::submitBlockEntities);
            renderer.setAfterTranslucentDispatch(neighbors::drawBlocks);
        }

        private void submitBlockEntities(SceneRenderContext context) {
            var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
            var pose = context.poseStack();
            for (var pos : positions) {
                var entity = region.getBlockEntity(pos);
                if (entity == null) continue;
                var state = dispatcher.tryExtractRenderState(entity, context.partialTicks(), null, null);
                if (state == null) continue;
                pose.pushPose();
                pose.translate(pos.getX(), pos.getY(), pos.getZ());
                dispatcher.submit(state, pose, context.submitStorage(), context.cameraState());
                pose.popPose();
            }
        }

        private void drawBlocks(SceneRenderContext context) {
            var client = Minecraft.getInstance();
            var models = client.getModelManager();
            var blocks = new ModelBlockRenderer(client.options.ambientOcclusion().get(), true, client.getBlockColors());
            var fluids = new FluidRenderer(models.getFluidStateModelSet());
            var vertices = context.bufferSource().getBuffer(renderType);
            for (var pos : positions) {
                var state = region.getBlockState(pos);
                if (state.getRenderShape() == RenderShape.MODEL) {
                    blocks.tesselateBlock(vertices::putBlockBakedQuad, pos.getX(), pos.getY(), pos.getZ(), region, pos,
                            state, models.getBlockStateModelSet().get(state), state.getSeed(pos));
                }
                var fluid = state.getFluidState();
                if (fluid.isEmpty()) continue;
                // Fluids emit section-local vertices. The scene camera expects world coordinates.
                var translated = new WorldSceneRenderer.VertexConsumerWrapper(vertices);
                translated.addOffset(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
                FluidRenderer.Output output = layer -> translated;
                var custom = models.getFluidStateModelSet().get(fluid).customRenderer();
                if (custom == null || !custom.renderFluid(fluids, fluid, region, pos, output, state)) {
                    fluids.tesselate(region, pos, output, state, fluid);
                }
            }
            context.bufferSource().endBatch(renderType);
        }
    }

    private static final class DirectionalScene extends GTSceneElement {

        private final BlockPos machinePos;
        private final BiPredicate<Direction, Integer> faceClickHandler;
        private final DirectionalFaceClickTracker clickTracker = new DirectionalFaceClickTracker();

        private DirectionalScene(BlockPos machinePos, BiPredicate<Direction, Integer> faceClickHandler) {
            this.machinePos = machinePos;
            this.faceClickHandler = faceClickHandler;
            addEventListener(UIEvents.MOUSE_LEAVE, this::cancelFaceClickOnMouseLeave);
            addEventListener(UIEvents.DRAG_END, this::resetInteractionAfterExternalDrag);
        }

        @Override
        public void drawBackgroundAdditional(IGUIContext context) {
            if (!(context instanceof GUIContext guiContext)) return;
            var hit = isHover() ? pickMachine(guiContext.localMouseX, guiContext.localMouseY) : null;
            lastHoverPosFace = faceOf(hit);
            lastHoverItem = hit == null ? null :
                    dummyWorld.getBlockState(machinePos).getCloneItemStack(dummyWorld, machinePos, false);
        }

        // LDLib updates its depth pick after the overlay pass. Trace the current pointer against the machine
        // shape directly, using the same perspective camera for hover, press and release.
        private @Nullable BlockHitResult pickMachine(float mouseX, float mouseY) {
            WorldSceneRenderer renderer = getRenderer();
            if (renderer == null || dummyWorld == null || getContentWidth() <= 0 || getPaddingHeight() <= 0) {
                return null;
            }
            float x = mouseX - getContentX();
            float y = mouseY - getContentY();
            float width = getContentWidth();
            float height = getPaddingHeight();
            if (x < 0 || x >= width || y < 0 || y >= height) return null;

            Vec3 eye = new Vec3(renderer.getEyePos());
            Vec3 forward = new Vec3(renderer.getLookAt()).subtract(eye).normalize();
            Vec3 right = forward.cross(new Vec3(renderer.getWorldUp())).normalize();
            Vec3 up = right.cross(forward);
            double scale = renderer.getViewHalfHeight(1) / height;
            Vec3 ray = forward.add(right.scale((2 * x - width) * scale)).add(up.scale((height - 2 * y) * scale));
            Vec3 end = eye.add(ray.scale(eye.distanceTo(Vec3.atCenterOf(machinePos)) + 1));
            var state = dummyWorld.getBlockState(machinePos);
            return dummyWorld.clipWithInteractionOverride(eye, end, machinePos, state.getShape(dummyWorld, machinePos),
                    state);
        }

        private @Nullable BlockPosFace faceOf(@Nullable BlockHitResult hit) {
            return hit == null ? null : new BlockPosFace(machinePos, hit.getDirection());
        }

        private @Nullable BlockPosFace pickFace(UIEvent event) {
            var mouse = getLocalMouse(event.x, event.y);
            return faceOf(pickMachine(mouse.x, mouse.y));
        }

        @Override
        protected void onMouseDown(UIEvent event) {
            if (event.target != this || !intractable) return;
            super.onMouseDown(event);
            lastClickPosFace = pickFace(event);
            clickTracker.press(event.button, lastClickPosFace);
            event.hasHandler = true;
        }

        @Override
        protected void onDragSourceUpdate(UIEvent event) {
            if (event.deltaX != 0 || event.deltaY != 0) clickTracker.cancel();
            super.onDragSourceUpdate(event);
            event.hasHandler = true;
        }

        @Override
        protected void onMouseUp(UIEvent event) {
            dragging = false;
            var modularUI = getModularUI();
            boolean samePressTarget = event.target == this && modularUI != null &&
                    modularUI.getLastMouseDownElement() == this;
            DirectionalFaceClickTracker.FaceClick click = clickTracker.release(event.button,
                    pickFace(event), samePressTarget);
            lastClickPosFace = null;
            if (click == null) return;

            lastSelectedPosFace = click.face();
            if (faceClickHandler.test(click.face().facing(), click.button())) {
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }

        private void cancelFaceClickOnMouseLeave(UIEvent event) {
            clickTracker.cancel();
            lastClickPosFace = null;
            lastHoverPosFace = null;
            lastHoverItem = null;
        }

        private void resetInteractionAfterExternalDrag(UIEvent event) {
            if (event.relatedTarget != this) {
                clickTracker.cancel();
                lastClickPosFace = null;
                dragging = false;
            }
        }
    }
}
