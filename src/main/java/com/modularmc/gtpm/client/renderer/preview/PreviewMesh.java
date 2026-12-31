package com.modularmc.gtpm.client.renderer.preview;

import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel;

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook;
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData.SortState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Render-thread geometry. Its level and positions remain unchanged until this mesh is closed. */
@OnlyIn(Dist.CLIENT)
@NullMarked
public final class PreviewMesh implements AutoCloseable {

    private final MultiblockPreviewLevel level;
    private final LongList positions;
    private final @Nullable ISceneBlockRenderHook hook;
    private final float scale;
    private final PoseStack pose = new PoseStack();
    private final RandomSource random = RandomSource.create();
    private final Matrix4f sortedView = new Matrix4f().zero();
    private final Matrix4f inverseView = new Matrix4f();
    private final Vector3f sortingOrigin = new Vector3f();
    private final VertexSorting sorting = VertexSorting.byDistance(sortingOrigin);
    private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
    private final @Nullable Layer[] layers = new Layer[RenderType.chunkBufferLayers().size()];
    private final ObjectList<RenderedBlockEntity> blockEntities = new ObjectArrayList<>();
    private int cursor;
    private int uploadCursor;
    private boolean compiled;
    private ModelBakery models = Minecraft.getInstance().getModelManager().getModelBakery();

    public PreviewMesh(MultiblockPreviewLevel level, LongList positions,
                       @Nullable ISceneBlockRenderHook hook, float scale) {
        this.level = level;
        this.positions = positions;
        this.hook = hook;
        this.scale = scale;
    }

    /** Advances only changed geometry, yielding after a frame's 2 ms compile budget. */
    public boolean compile(Matrix4f modelView) {
        var currentModels = Minecraft.getInstance().getModelManager().getModelBakery();
        if (models != currentModels) {
            close();
            models = currentModels;
        }
        if (compiled) return true;
        long deadline = System.nanoTime() + 2_000_000;
        ModelBlockRenderer.enableCaching();
        try {
            while (cursor < positions.size()) {
                compileBlock(position.set(positions.getLong(cursor++)));
                if (System.nanoTime() >= deadline) return false;
            }
            while (uploadCursor < layers.length) {
                int index = uploadCursor++;
                var layer = layers[index];
                if (layer != null) {
                    boolean translucent = index == RenderType.translucent().getChunkLayerId();
                    if (translucent) prepareSorting(modelView);
                    layer.upload(translucent ? sorting : null);
                }
                if (System.nanoTime() >= deadline && uploadCursor < layers.length) return false;
            }
            compiled = true;
            return true;
        } finally {
            ModelBlockRenderer.clearCache();
        }
    }

    private void compileBlock(BlockPos pos) {
        var client = Minecraft.getInstance();
        var dispatcher = client.getBlockRenderer();
        var state = level.getBlockState(pos);
        var blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            var renderer = client.getBlockEntityRenderDispatcher().getRenderer(blockEntity);
            if (renderer != null && blockEntity.getType().isValid(state)) {
                blockEntities.add(new RenderedBlockEntity(blockEntity, renderer));
            }
        }
        if (state.getRenderShape() == RenderShape.MODEL) {
            var model = dispatcher.getBlockModel(state);
            var data = blockEntity == null ? ModelData.EMPTY : blockEntity.getModelData();
            data = model.getModelData(level, pos, state, data);
            long seed = state.getSeed(pos);
            random.setSeed(seed);
            pose.pushPose();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            if (scale != 1) {
                pose.translate(0.5, 0.5, 0.5);
                pose.scale(scale, scale, scale);
                pose.translate(-0.5, -0.5, -0.5);
            }
            for (var type : model.getRenderTypes(state, random, data)) {
                var vertices = layer(type).vertices;
                if (hook != null) hook.applyVertexConsumerWrapper(level, pos, state, vertices, type, 0);
                dispatcher.getModelRenderer().tesselateBlock(level, model, state, pos, pose, vertices,
                        false, random, seed, OverlayTexture.NO_OVERLAY, data, type);
                vertices.clearColor();
            }
            pose.popPose();
        }
        var fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            var type = ItemBlockRenderTypes.getRenderLayer(fluid);
            var vertices = layer(type).vertices;
            if (hook != null) hook.applyVertexConsumerWrapper(level, pos, state, vertices, type, 0);
            vertices.setOffsetX(pos.getX() & ~15);
            vertices.setOffsetY(pos.getY() & ~15);
            vertices.setOffsetZ(pos.getZ() & ~15);
            dispatcher.renderLiquid(pos, level, vertices, state, fluid);
            vertices.clearOffset();
            vertices.clearColor();
        }
    }

    private Layer layer(RenderType type) {
        int index = type.getChunkLayerId();
        var layer = layers[index];
        if (layer == null) layers[index] = layer = new Layer();
        return layer;
    }

    public void render(Matrix4f modelView, Matrix4f projection, PoseStack poseStack, float partialTick) {
        render(modelView, projection, poseStack, partialTick, modelView, Vec3.ZERO);
    }

    /**
     * Draws the compiled mesh on the render thread. The pose and model view include the mesh translation for
     * block entities and sorting. Chunk shaders need the same translation as a separate camera-relative offset
     * because they compute fog distance before applying the model view.
     */
    public void render(Matrix4f modelView, Matrix4f projection, PoseStack poseStack, float partialTick,
                       Matrix4f cameraView, Vec3 offset) {
        for (var type : RenderType.chunkBufferLayers()) {
            if (type == RenderType.translucent()) renderBlockEntities(poseStack, partialTick);
            var layer = layers[type.getChunkLayerId()];
            if (layer == null || layer.buffer == null) continue;
            RenderSystem.setShaderColor(1, 1, 1, 1);
            type.setupRenderState();
            try {
                layer.buffer.bind();
                if (layer.translucency != null && !sortedView.equals(modelView)) {
                    prepareSorting(modelView);
                    var translucency = layer.translucency;
                    layer.buffer
                            .uploadIndexBuffer(translucency.state.buildSortedIndexBuffer(translucency.memory, sorting));
                    translucency.memory.clear();
                }
                var shader = Objects.requireNonNull(RenderSystem.getShader(), "Preview layer did not bind a shader");
                var chunkOffset = shader.CHUNK_OFFSET;
                if (chunkOffset == null || offset == Vec3.ZERO) {
                    layer.buffer.drawWithShader(modelView, projection, shader);
                } else {
                    chunkOffset.set((float) offset.x, (float) offset.y, (float) offset.z);
                    try {
                        layer.buffer.drawWithShader(cameraView, projection, shader);
                    } finally {
                        chunkOffset.set(0f, 0f, 0f);
                    }
                }
            } finally {
                VertexBuffer.unbind();
                type.clearRenderState();
            }
        }
    }

    private void prepareSorting(Matrix4f modelView) {
        inverseView.set(modelView).invertAffine().getTranslation(sortingOrigin);
        sortedView.set(modelView);
    }

    private void renderBlockEntities(PoseStack poseStack, float partialTick) {
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (var entry : blockEntities) {
            var pos = entry.entity.getBlockPos();
            poseStack.pushPose();
            try {
                poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
                entry.renderer.render(entry.entity, partialTick, poseStack, buffers,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } finally {
                poseStack.popPose();
            }
        }
        buffers.endBatch();
    }

    @Override
    public void close() {
        for (int i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer == null) continue;
            if (layer.buffer != null) layer.buffer.close();
            if (!layer.uploaded) layer.memory.close();
            if (layer.translucency != null) layer.translucency.memory.close();
            layers[i] = null;
        }
        blockEntities.clear();
        compiled = false;
        cursor = 0;
        uploadCursor = 0;
    }

    private record RenderedBlockEntity(BlockEntity entity, BlockEntityRenderer<BlockEntity> renderer) {}

    private record Translucency(SortState state, ByteBufferBuilder memory) {}

    private static final class Layer {

        private final ByteBufferBuilder memory = new ByteBufferBuilder(65_536);
        private final BufferBuilder builder = new BufferBuilder(memory, VertexFormat.Mode.QUADS,
                DefaultVertexFormat.BLOCK);
        private final Vertices vertices = new Vertices(builder);
        private @Nullable VertexBuffer buffer;
        private @Nullable Translucency translucency;
        private boolean uploaded;

        private void upload(@Nullable VertexSorting sorting) {
            try {
                var mesh = builder.build();
                if (mesh != null) {
                    if (sorting != null) {
                        translucency = new Translucency(mesh.sortQuads(memory, sorting), new ByteBufferBuilder(65_536));
                    }
                    buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    buffer.bind();
                    try {
                        buffer.upload(mesh);
                    } finally {
                        VertexBuffer.unbind();
                    }
                }
            } finally {
                memory.close();
                uploaded = true;
            }
        }
    }

    /** Keep fluent writes on the wrapper, including tint and both light/overlay coordinates. */
    private static final class Vertices extends WorldSceneRenderer.VertexConsumerWrapper {

        private final VertexConsumer target;

        private Vertices(VertexConsumer target) {
            super(target);
            this.target = target;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            super.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            super.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            target.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            target.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            target.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            target.setNormal(x, y, z);
            return this;
        }
    }
}
