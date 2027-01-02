package com.modularmc.gtpm.client.model.machine;

import com.modularmc.gtpm.api.machine.feature.IMachineFeature;
import com.modularmc.gtpm.client.model.ModelSubmission;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** A dynamic machine layer. Read machine and level data only during client-side extraction. */
public interface IMachineRendererModel<T extends IMachineFeature> {

    /** Snapshot this layer for the current frame, or return null when it is hidden. */
    @Nullable ModelSubmission extract(T machine, float partialTick);

    /** Snapshot the optional item effect. The ordinary model is supplied separately. */
    default @Nullable ModelSubmission extractItem(ItemStack stack, ItemDisplayContext displayContext) {
        return null;
    }

    default boolean shouldRenderOffScreen(T machine) {
        return false;
    }

    default boolean shouldRender(T machine, Vec3 cameraPos) {
        return Vec3.atCenterOf(machine.self().getBlockPos()).closerThan(cameraPos, this.getViewDistance());
    }

    default int getViewDistance() {
        return 64;
    }

    default AABB getRenderBoundingBox(T machine) {
        BlockPos pos = machine.self().getBlockPos();
        return AABB.encapsulatingFullBlocks(pos.offset(-1, -1, -1), pos.offset(1, 1, 1));
    }
}
