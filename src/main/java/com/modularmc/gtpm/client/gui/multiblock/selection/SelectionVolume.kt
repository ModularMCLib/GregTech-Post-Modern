package com.modularmc.gtpm.client.gui.multiblock.selection

import net.minecraft.core.BlockPos

/** Inclusive integer corners, independent of the camera and the order in which the player picked them.  */
@JvmRecord
data class SelectionVolume(val min: BlockPos, val max: BlockPos) {
    fun contains(pos: Long): Boolean {
        return BlockPos.getX(pos) >= min.getX() && BlockPos.getX(pos) <= max.getX() && BlockPos.getY(pos) >= min.getY() && BlockPos.getY(
            pos
        ) <= max.getY() && BlockPos.getZ(pos) >= min.getZ() && BlockPos.getZ(pos) <= max.getZ()
    }

    fun width(): Int {
        return max.getX() - min.getX() + 1
    }

    fun height(): Int {
        return max.getY() - min.getY() + 1
    }

    fun depth(): Int {
        return max.getZ() - min.getZ() + 1
    }

    companion object {
        @JvmStatic
        fun between(first: BlockPos, second: BlockPos): SelectionVolume {
            return SelectionVolume(BlockPos.min(first, second), BlockPos.max(first, second))
        }
    }
}
