package com.modularmc.gtpm.client.gui.multiblock.selection;

import net.minecraft.core.BlockPos;

import org.jspecify.annotations.NullMarked;

/** Inclusive integer corners, independent of the camera and the order in which the player picked them. */
@NullMarked
public record SelectionVolume(BlockPos min, BlockPos max) {

    public static SelectionVolume between(BlockPos first, BlockPos second) {
        return new SelectionVolume(BlockPos.min(first, second), BlockPos.max(first, second));
    }

    public boolean contains(long pos) {
        return BlockPos.getX(pos) >= min.getX() && BlockPos.getX(pos) <= max.getX() &&
                BlockPos.getY(pos) >= min.getY() && BlockPos.getY(pos) <= max.getY() &&
                BlockPos.getZ(pos) >= min.getZ() && BlockPos.getZ(pos) <= max.getZ();
    }

    public int width() {
        return max.getX() - min.getX() + 1;
    }

    public int height() {
        return max.getY() - min.getY() + 1;
    }

    public int depth() {
        return max.getZ() - min.getZ() + 1;
    }
}
