package com.modularmc.gtpm.client.gui.multiblock.selection

import it.unimi.dsi.fastutil.longs.*
import net.minecraft.core.BlockPos

/** One preview's selection, in packed scene coordinates. The last selected block anchors contextual actions.  */
class PreviewSelection {
    enum class Mode {
        REPLACE,
        ADD,
        TOGGLE
    }

    private val positions = LongLinkedOpenHashSet()
    private val view: LongSet = LongSets.unmodifiable(positions)
    private var volume: SelectionVolume? = null

    fun volume(): SelectionVolume? {
        return volume
    }

    fun copyFrom(other: PreviewSelection) {
        select(other.positions(), Mode.REPLACE)
        volume = other.volume()
    }

    fun positions(): LongSet {
        return view
    }

    fun primary(): Long {
        return positions.lastLong()
    }

    fun clear() {
        volume = null
        positions.clear()
    }

    fun retainVisible(visible: LongList) {
        if (positions.isEmpty()) return
        val retained = LongLinkedOpenHashSet(positions.size)
        for (i in visible.indices) {
            val pos = visible.getLong(i)
            if (positions.contains(pos)) retained.add(pos)
        }
        if (retained.size < positions.size) {
            positions.retainAll(retained)
            volume = null
        }
    }

    fun select(hits: LongCollection, mode: Mode) {
        volume = null
        if (mode == Mode.REPLACE) positions.clear()
        val iterator = hits.iterator()
        while (iterator.hasNext()) include(iterator.nextLong(), mode)
    }

    /** Right-click inside a group moves its anchor without losing the rest of the selection.  */
    fun focus(pos: Long) {
        if (!positions.contains(pos)) clear()
        positions.addAndMoveToLast(pos)
    }

    private fun include(pos: Long, mode: Mode) {
        if (mode == Mode.TOGGLE && positions.remove(pos)) return
        positions.addAndMoveToLast(pos)
    }

    /** Test actual scene coordinates, including the depth interval, only once on release.  */
    fun box(bounds: SelectionVolume, anchor: Long, visible: LongList, mode: Mode) {
        if (mode == Mode.REPLACE) positions.clear()
        for (i in visible.indices) {
            val pos = visible.getLong(i)
            if (bounds.contains(pos)) include(pos, mode)
        }
        if (positions.contains(anchor)) positions.addAndMoveToLast(anchor)
        volume = if (mode == Mode.REPLACE && !positions.isEmpty()) bounds else null
    }

    companion object {
        @JvmStatic
        fun scenePosition(relative: BlockPos): Long {
            return BlockPos.offset(relative.asLong(), 0, 64, 0)
        }
    }
}
