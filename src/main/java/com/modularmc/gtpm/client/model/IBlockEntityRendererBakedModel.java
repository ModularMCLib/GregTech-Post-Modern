package com.modularmc.gtpm.client.model;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

import java.util.List;

/** A block-state model whose animated layers are extracted by a block entity renderer on the client thread. */
public interface IBlockEntityRendererBakedModel<T extends BlockEntity> extends DynamicBlockStateModel {

    /** The entity type accepted by this model for this resource reload. */
    BlockEntityType<? extends T> getBlockEntityType();

    /** Capture immutable draw commands for this frame. Hidden layers contribute no commands. */
    List<ModelSubmission> extract(T blockEntity, float partialTick, Vec3 cameraPos);

    /** Whether the animated layer can extend beyond its block. */
    boolean shouldRenderOffScreen(T blockEntity);

    /** Maximum distance from the camera in blocks. */
    int getViewDistance();

    /** Test the live entity during visibility determination, before extracting a frame. */
    boolean shouldRender(T blockEntity, Vec3 cameraPos);

    /** Conservative world-space bounds for the current frame. */
    default AABB getRenderBoundingBox(T blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return AABB.encapsulatingFullBlocks(pos.offset(-1, -1, -1), pos.offset(1, 1, 1));
    }
}
