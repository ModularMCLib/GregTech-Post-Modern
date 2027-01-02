package com.modularmc.gtpm.client.renderer.preview;

import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel;
import com.modularmc.gtpm.client.model.GTModelProperties;

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook;
import com.lowdragmc.lowdraglib2.client.scene.SceneRenderContext;
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Static geometry belongs to one preview and one atlas generation. Dynamic block entities are extracted each frame. */
@NullMarked
public final class PreviewMesh implements AutoCloseable {

    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Vector4f WHITE = new Vector4f(1);
    private static final Vector3f ZERO = new Vector3f();

    private final MultiblockPreviewLevel level;
    private final BlockAndTintGetter view;
    private final LongList positions;
    private final @Nullable ISceneBlockRenderHook hook;
    private final float scale;
    private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
    private final EnumMap<ChunkSectionLayer, Layer> layers = new EnumMap<>(ChunkSectionLayer.class);
    private final List<BlockEntity> blockEntities = new ObjectArrayList<>();
    private final Minecraft client = Minecraft.getInstance();
    private final ModelBlockRenderer blockRenderer;
    private final Matrix4f sortedView = new Matrix4f().zero();
    private final Vector3f sortingOrigin = new Vector3f();
    private final VertexSorting sorting = VertexSorting.byDistance(sortingOrigin);
    private BlockStateModelSet models;
    private FluidRenderer fluids;
    private int cursor;
    private int uploadCursor;
    private int color = -1;
    private final Vector3f translation = new Vector3f();
    private final BlockQuadOutput quads = (x, y, z, quad, instance) ->
            vertices(quad.materialInfo().layer()).putBlockBakedQuad(x, y, z, quad, instance);
    private final BlockQuadOutput opaque = (x, y, z, quad, instance) ->
            vertices(ChunkSectionLayer.SOLID).putBlockBakedQuad(x, y, z, quad, instance);
    private @Nullable FeatureRenderDispatcher features;

    public PreviewMesh(MultiblockPreviewLevel level, LongList positions, @Nullable ISceneBlockRenderHook hook, float scale) {
        this.level = level;
        this.view = GTModelProperties.view(level);
        this.positions = positions;
        this.hook = hook;
        this.scale = scale;
        blockRenderer = new ModelBlockRenderer(client.options.ambientOcclusion().get(), false, client.getBlockColors());
        models = client.getModelManager().getBlockStateModelSet();
        fluids = new FluidRenderer(client.getModelManager().getFluidStateModelSet());
    }

    /** Keep the 2 ms frame budget across both block tessellation and per-layer GPU uploads. */
    public boolean compile(Matrix4f modelView) {
        var manager = client.getModelManager();
        if (models != manager.getBlockStateModelSet()) {
            close();
            models = manager.getBlockStateModelSet();
            fluids = new FluidRenderer(manager.getFluidStateModelSet());
        }
        if (uploadCursor == LAYERS.length) return true;
        long deadline = System.nanoTime() + 2_000_000;
        BlockModelLighter.enableCaching();
        try {
            while (cursor < positions.size()) {
                compileBlock(position.set(positions.getLong(cursor++)));
                if (System.nanoTime() >= deadline) return false;
            }
            while (uploadCursor < LAYERS.length) {
                var type = LAYERS[uploadCursor++];
                var layer = layers.get(type);
                if (layer != null) {
                    if (type.translucent()) prepareSorting(modelView);
                    layer.upload(type.translucent() ? sorting : null);
                }
                if (System.nanoTime() >= deadline) break;
            }
            return uploadCursor == LAYERS.length;
        } finally {
            BlockModelLighter.clearCache();
        }
    }

    private void compileBlock(BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.hasBlockEntity()) {
            var entity = level.getBlockEntity(pos);
            if (entity != null && entity.getType().isValid(state) &&
                    client.getBlockEntityRenderDispatcher().getRenderer(entity) != null) blockEntities.add(entity);
        }
        var offset = hook == null ? null : hook.getOffset(level, pos, state);
        color = hook == null ? -1 : hook.getColorMultiplier(level, pos, state);
        translation.set(pos.getX(), pos.getY(), pos.getZ());
        if (offset != null) translation.add(offset);
        if (state.getRenderShape() == RenderShape.MODEL) {
            var output = ModelBlockRenderer.forceOpaque(client.options.cutoutLeaves().get(), state) ? opaque : quads;
            blockRenderer.tesselateBlock(output, 0, 0, 0, view, pos, state, models.get(state), state.getSeed(pos));
        }
        var fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            // Fluid renderers emit coordinates relative to a section, unlike the local block quads above.
            translation.sub((pos.getX() & 15) * scale, (pos.getY() & 15) * scale, (pos.getZ() & 15) * scale);
            var custom = client.getModelManager().getFluidStateModelSet().get(fluid).customRenderer();
            if (custom == null || !custom.renderFluid(fluids, fluid, view, pos, this::vertices, state)) {
                fluids.tesselate(view, pos, this::vertices, state, fluid);
            }
        }
    }

    private VertexConsumer vertices(ChunkSectionLayer type) {
        var vertices = layers.computeIfAbsent(type, Layer::new).vertices;
        vertices.setColorMultiplier(ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color), ARGB.alphaFloat(color));
        vertices.clearOffset();
        float inset = (1 - scale) * .5f;
        vertices.addOffset(translation.x + inset, translation.y + inset, translation.z + inset);
        return vertices;
    }

    /** Submit scene entities into LDLib's own feature pass, between opaque and translucent terrain. */
    public void submitScene(SceneRenderContext context) {
        var viewMatrix = RenderSystem.getModelViewMatrix();
        if (!compile(viewMatrix)) return;
        drawOpaque(viewMatrix);
        submitEntities(context.poseStack(), context.submitStorage(), context.cameraState(), context.cameraState().pos,
                context.partialTicks());
    }

    /** The world preview runs after the world's opaque dispatch, so its local nodes have their own lifetime. */
    public void drawWorld(Matrix4f modelView, PoseStack pose, CameraRenderState camera, Vec3 offset, float partialTick) {
        drawOpaque(modelView);
        if (!blockEntities.isEmpty()) {
            var buffers = client.renderBuffers();
            if (features == null) {
                features = new FeatureRenderDispatcher(new SubmitNodeStorage(), client.getModelManager(),
                        buffers.bufferSource(), client.getAtlasManager(), buffers.outlineBufferSource(),
                        buffers.crumblingBufferSource(), client.font, client.gameRenderer.getGameRenderState());
            }
            try {
                submitEntities(pose, features.getSubmitNodeStorage(), camera, camera.pos.subtract(offset), partialTick);
                features.renderSolidFeatures();
                buffers.bufferSource().endBatch();
                features.renderTranslucentFeatures();
                buffers.bufferSource().endBatch();
                buffers.crumblingBufferSource().endBatch();
                features.renderTranslucentParticles();
            } finally {
                features.clearSubmitNodes();
                features.endFrame();
            }
        }
        drawTranslucent(modelView);
    }

    private void submitEntities(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera,
                                Vec3 eye, float partialTick) {
        var dispatcher = client.getBlockEntityRenderDispatcher();
        for (var entity : blockEntities) {
            var renderer = dispatcher.getRenderer(entity);
            if (renderer == null || !renderer.shouldRender(entity, eye)) continue;
            var state = renderer.createRenderState();
            renderer.extractRenderState(entity, state, partialTick, eye, null);
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            var pos = entity.getBlockPos();
            pose.pushPose();
            try {
                pose.translate(pos.getX(), pos.getY(), pos.getZ());
                if (hook != null) hook.applyBESR(level, pos, entity, pose, partialTick);
                dispatcher.submit(state, pose, collector, camera);
            } finally {
                pose.popPose();
            }
        }
    }

    private void drawOpaque(Matrix4f modelView) {
        for (var layer : layers.values()) if (!layer.type.translucent()) layer.draw(modelView);
    }

    /** Reorder only the index buffer as the camera or the projected structure moves. */
    public void drawTranslucent(Matrix4f modelView) {
        var layer = layers.get(ChunkSectionLayer.TRANSLUCENT);
        if (uploadCursor != LAYERS.length || layer == null) return;
        if (!sortedView.equals(modelView)) {
            prepareSorting(modelView);
            layer.sort(sorting);
        }
        layer.draw(modelView);
    }

    private void prepareSorting(Matrix4f modelView) {
        sortedView.set(modelView).invertAffine().getTranslation(sortingOrigin);
        sortedView.set(modelView);
    }

    @Override
    public void close() {
        layers.values().forEach(Layer::close);
        layers.clear();
        if (features != null) {
            features.close();
            features = null;
        }
        blockEntities.clear();
        level.clearRenderData();
        cursor = 0;
        uploadCursor = 0;
    }

    private final class Layer implements AutoCloseable {

        private final ChunkSectionLayer type;
        private final RenderType material;
        private final ByteBufferBuilder memory = new ByteBufferBuilder(65_536);
        private @Nullable ByteBufferBuilder sortMemory;
        private final BufferBuilder builder = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        private final Vertices vertices = new Vertices(builder);
        private @Nullable GpuBuffer buffer;
        private @Nullable GpuBuffer indices;
        private MeshData.@Nullable SortState sortingState;
        private int count;

        private Layer(ChunkSectionLayer type) {
            this.type = type;
            material = switch (type) {
                case SOLID -> RenderTypes.solidMovingBlock();
                case CUTOUT -> RenderTypes.cutoutMovingBlock();
                case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
            };
        }

        private void upload(@Nullable VertexSorting order) {
            try (memory; var mesh = builder.build()) {
                if (mesh == null) return;
                var device = RenderSystem.getDevice();
                count = mesh.drawState().indexCount();
                buffer = device.createBuffer(() -> "GTPM preview " + type, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                if (order != null) {
                    sortMemory = new ByteBufferBuilder(65_536);
                    sortingState = mesh.sortQuads(sortMemory, order);
                    indices = device.createBuffer(() -> "GTPM preview order", GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_COPY_DST,
                            mesh.indexBuffer());
                }
            }
        }

        private void sort(VertexSorting order) {
            if (sortingState == null) return;
            try (var sorted = sortingState.buildSortedIndexBuffer(sortMemory, order)) {
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(indices.slice(), sorted.byteBuffer());
            }
        }

        private void draw(Matrix4f modelView) {
            if (buffer == null) return;
            var target = material.outputTarget().getRenderTarget();
            var colorView = RenderSystem.outputColorTextureOverride != null ?
                    RenderSystem.outputColorTextureOverride : target.getColorTextureView();
            var depthView = RenderSystem.outputDepthTextureOverride != null ?
                    RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
            var transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, WHITE, ZERO, IDENTITY);
            var sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            var index = indices == null ? sequential.getBuffer(count) : indices;
            var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            var samplers = RenderSystem.getSamplerCache();
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "GTPM preview " + type, colorView, OptionalInt.empty(), depthView, OptionalDouble.empty())) {
                pass.setPipeline(material.pipeline());
                var scissor = RenderSystem.getScissorStateForRenderTypeDraws();
                if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.bindTexture("Sampler0", atlas.getTextureView(), samplers.getSampler(AddressMode.CLAMP_TO_EDGE,
                        AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.NEAREST, true));
                pass.bindTexture("Sampler2", client.gameRenderer.lightmap(), samplers.getClampToEdge(FilterMode.LINEAR));
                pass.setVertexBuffer(0, buffer);
                pass.setIndexBuffer(index, sortingState == null ? sequential.type() : sortingState.indexType());
                pass.drawIndexed(0, 0, count, 1);
            }
        }

        @Override
        public void close() {
            memory.close();
            if (sortMemory != null) sortMemory.close();
            if (buffer != null) buffer.close();
            if (indices != null) indices.close();
        }
    }

    /** Keep fluent fluid vertex writes on the wrapper until the tint has been applied. */
    private final class Vertices extends WorldSceneRenderer.VertexConsumerWrapper {

        private Vertices(VertexConsumer target) {
            super(target);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            super.addVertex(x * scale, y * scale, z * scale);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            super.setUv(u, v);
            return this;
        }
    }
}
