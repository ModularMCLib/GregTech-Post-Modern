package com.modularmc.gtpm.client.gui.multiblock.selection

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout
import it.unimi.dsi.fastutil.longs.*
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import net.minecraft.core.BlockPos
import java.util.function.IntFunction

/** Instances of the same editable character in a preview, including rotated chain segments.  */
class TemplateLinks private constructor(private val next: Long2LongMap) {
    /** Each selected instance owns the gap up to the next selected one, so groups need no deduplication.  */
    fun related(selected: LongSet): LongList {
        if (next.isEmpty() || selected.isEmpty()) return LongList.of()
        val linked = LongArrayList()
        val iterator = selected.iterator()
        while (iterator.hasNext()) {
            val pos = iterator.nextLong()
            var other = next.getOrDefault(pos, pos)
            while (!selected.contains(other)) {
                linked.add(other)
                other = next.get(other)
            }
        }
        return linked
    }

    companion object {
        @JvmField
        val EMPTY: TemplateLinks = TemplateLinks(Long2LongMaps.EMPTY_MAP)

        /** Index once per resolved draft. Ordinary scans have no shared cells.  */
        @JvmStatic
        fun of(layout: PatternLayout, relativePosition: IntFunction<BlockPos>): TemplateLinks {
            if (layout.repeats.isEmpty() && layout.modules.isEmpty()) return EMPTY
            val cells = layout.packedCells
            val declarations = Object2ObjectOpenHashMap<String, Long2LongOpenHashMap>()
            val paths = Object2ObjectOpenHashMap<String, Long2LongOpenHashMap>()
            val next = Long2LongOpenHashMap()
            for (i in cells.indices) {
                val path = cells.declarationPath(i)
                val heads = paths.getOrPut(path) {
                    val at = path.lastIndexOf("/fragment:")
                    declarations.getOrPut(if (at < 0) path else path.substring(at)) { Long2LongOpenHashMap() }
                }
                val key = cells.templatePosition(i)
                val pos: Long = PreviewSelection.scenePosition(relativePosition.apply(i))
                val first = heads.getOrDefault(key, pos)
                if (first == pos) {
                    heads.put(key, pos)
                    continue
                }
                // Insert after the first instance. Unique cells never enter the retained index.
                next.put(pos, next.getOrDefault(first, first))
                next.put(first, pos)
            }
            return if (next.isEmpty()) EMPTY else TemplateLinks(next)
        }
    }
}
