package com.modularmc.gtpm.client.gui.multiblock.selection

import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongCollection
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.longs.LongSet
import net.minecraft.core.BlockPos

/** Keep individual outlines on small builds. Coalesce large groups once, without enclosing any missing cells.  */
internal class OutlineBoxes {
    private val starts = LongArrayList()
    private val ends = LongArrayList()

    fun clear() {
        starts.clear()
        ends.clear()
    }

    fun add(position: Long) {
        check(ends.isEmpty()) { "Clear the previous outline before collecting a new group" }
        starts.add(position)
    }

    fun set(positions: LongCollection) {
        clear()
        starts.addAll(positions)
    }

    val isEmpty: Boolean
        get() = starts.isEmpty()

    fun prepare() {
        if (starts.size > GRID_LIMIT && ends.isEmpty()) merge()
    }

    fun size(): Int {
        return starts.size
    }

    fun min(index: Int): Long {
        return starts.getLong(index)
    }

    fun max(index: Int): Long {
        return if (ends.isEmpty()) starts.getLong(index) else ends.getLong(index)
    }

    private fun merge() {
        val remaining = LongOpenHashSet(starts)
        for (i in starts.indices) {
            val pos = starts.getLong(i)
            if (!remaining.remove(pos)) continue
            val x = BlockPos.getX(pos)
            val y = BlockPos.getY(pos)
            val z = BlockPos.getZ(pos)
            var left = x
            var right = x
            var front = z
            var back = z
            var bottom = y
            var top = y
            while (takeX(remaining, left - 1, y, z)) left--
            while (takeX(remaining, right + 1, y, z)) right++
            while (take(remaining, y, left, right, front - 1, front - 1)) front--
            while (take(remaining, y, left, right, back + 1, back + 1)) back++
            while (take(remaining, bottom - 1, left, right, front, back)) bottom--
            while (take(remaining, top + 1, left, right, front, back)) top++
            // At most one box per input position, so only the consumed prefix is overwritten.
            starts.set(ends.size, BlockPos.asLong(left, bottom, front))
            ends.add(BlockPos.asLong(right, top, back))
        }
        starts.size(ends.size)
    }

    companion object {
        private const val GRID_LIMIT = 256
        private fun takeX(remaining: LongSet, x: Int, y: Int, z: Int): Boolean {
            val pos = BlockPos.asLong(x, y, z)
            return BlockPos.getX(pos) == x && remaining.remove(pos)
        }

        private fun take(remaining: LongSet, y: Int, left: Int, right: Int, front: Int, back: Int): Boolean {
            // A neighbour outside the packed coordinate range would wrap to the opposite edge.
            val corner = BlockPos.asLong(left, y, front)
            if (BlockPos.getY(corner) != y || BlockPos.getZ(corner) != front) return false
            for (z in front..back) {
                for (x in left..right) {
                    if (!remaining.contains(BlockPos.asLong(x, y, z))) return false
                }
            }
            for (z in front..back) {
                for (x in left..right) remaining.remove(BlockPos.asLong(x, y, z))
            }
            return true
        }
    }
}
