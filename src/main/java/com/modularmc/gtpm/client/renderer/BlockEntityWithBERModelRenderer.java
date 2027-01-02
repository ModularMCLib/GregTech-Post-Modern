package com.modularmc.gtpm.client.renderer;

import com.modularmc.gtpm.client.model.IBlockEntityRendererBakedModel;
import com.modularmc.gtpm.client.model.ModelSubmission;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@NullMarked
public class BlockEntityWithBERModelRenderer<T extends BlockEntity>
                                           implements BlockEntityRenderer<T, BlockEntityWithBERModelRenderer.Frame> {

    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();
    private final BlockModelResolver resolver;

    public BlockEntityWithBERModelRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.blockModelResolver();
    }

    public static final class Frame extends BlockEntityRenderState {
        private List<ModelSubmission> submissions = List.of();
        private final BlockModelRenderState fallback = new BlockModelRenderState();
    }

    @Override
    public Frame createRenderState() {
        return new Frame();
    }

    @Override
    public void extractRenderState(T entity, Frame frame, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, frame, partialTick, cameraPos, breakProgress);
        var model = model(entity);
        if (model != null) {
            frame.fallback.clear();
            frame.submissions = model.extract(entity, partialTick, cameraPos);
        } else {
            frame.submissions = List.of();
            resolver.update(frame.fallback, entity.getBlockState(), DISPLAY);
        }
    }

    @Override
    public void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!frame.fallback.isEmpty()) {
            frame.fallback.submit(pose, collector, frame.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        for (var submission : frame.submissions) {
            submission.submit(pose, collector, frame.lightCoords, OverlayTexture.NO_OVERLAY);
        }
    }

    @Override
    public boolean shouldRender(T entity, Vec3 cameraPos) {
        var model = model(entity);
        return model != null ? model.shouldRender(entity, cameraPos) : BlockEntityRenderer.super.shouldRender(entity, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(T entity) {
        var model = model(entity);
        if (model == null) return BlockEntityRenderer.super.getRenderBoundingBox(entity);
        return model.shouldRenderOffScreen(entity) ? AABB.INFINITE : model.getRenderBoundingBox(entity);
    }

    private @Nullable IBlockEntityRendererBakedModel<T> model(T entity) {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(entity.getBlockState());
        if (!(model instanceof IBlockEntityRendererBakedModel<?> animated)) return null;
        if (animated.getBlockEntityType() != entity.getType()) return null;
        // The matching registry entry above supplies both the model and its entity type.
        @SuppressWarnings("unchecked")
        var typed = (IBlockEntityRendererBakedModel<T>) animated;
        return typed;
    }
}
