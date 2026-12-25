package com.modularmc.gtpm.client.gui.multiblock.selection

import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import it.unimi.dsi.fastutil.longs.LongCollection
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos

/** World-space outlines share the preview's depth buffer. Selection changes never recompile the block mesh.  */
class PreviewOutlines {
    private val selected = OutlineBoxes()
    private val linked = OutlineBoxes()
    private val hatches = OutlineBoxes()
    private val fills = OutlineBoxes()
    private val replacements = OutlineBoxes()
    var selectionColor: Int = 0x3edcff
    private val removals = OutlineBoxes()
    private val conflicts = OutlineBoxes()
    private val pose = PoseStack()

    fun clear() {
        selected.clear()
        linked.clear()
        hatches.clear()
        fills.clear()
        replacements.clear()
        removals.clear()
        conflicts.clear()
    }

    fun select(positions: LongCollection) {
        selected.set(positions)
        linked.clear()
    }

    fun link(pos: Long) {
        linked.add(pos)
    }

    fun add(pos: Long, cell: StructurePreview.Cell, showChanges: Boolean) {
        if (cell.conflict) conflicts.add(pos)
        else if (cell.demolitionTarget()) removals.add(pos)
        else {
            if (showChanges) {
                val part = cell.representative()
                when (part.action) {
                    CellAction.PLACE -> if (part.installed == null) fills.add(pos) else replacements.add(pos)
                    CellAction.CLEAR_FOR_AIR, CellAction.UPDATE_DIRECTION -> replacements.add(pos)
                    else -> Unit
                }
            }
            for (part in cell.contributions) {
                if (part.hatchReplaceable) {
                    hatches.add(pos)
                    break
                }
            }
        }
    }

    fun draw(
        selection: PreviewSelection, ports: Boolean, dragging: SelectionVolume?,
        mode: PreviewSelection.Mode
    ) {
        if (dragging == null && selection.positions().isEmpty() && removals.isEmpty && conflicts.isEmpty && fills.isEmpty && replacements.isEmpty &&
            (!ports || hatches.isEmpty)
        ) return
        val buffers = Minecraft.getInstance().renderBuffers().bufferSource()
        val volume = if (dragging == null) selection.volume() else dragging
        val color = if (dragging == null) selectionColor else when (mode) {
            PreviewSelection.Mode.REPLACE -> selectionColor
            PreviewSelection.Mode.ADD -> 0x4bbaff
            PreviewSelection.Mode.TOGGLE -> 0xffa047
        }
        val red = (color shr 16) / 255f
        val green = (color shr 8 and 255) / 255f
        val blue = (color and 255) / 255f
        if (volume != null) {
            val fill = buffers.getBuffer(RenderType.debugFilledBox())
            val min = volume.min
            val max = volume.max
            LevelRenderer.addChainedFilledBoxVertices(
                pose, fill,
                min.getX() - 0.012, min.getY() - 0.012, min.getZ() - 0.012,
                max.getX() + 1.012, max.getY() + 1.012, max.getZ() + 1.012, red, green, blue,
                if (dragging == null) 0.09f else 0.24f
            )
            buffers.endBatch(RenderType.debugFilledBox())
        }
        val lines = buffers.getBuffer(RenderType.lines())
        boxes(lines, fills, 0x54f79d, 0.002)
        boxes(lines, replacements, 0xffa047, 0.003)
        if (ports) boxes(lines, hatches, 0x3edcff, 0.002)
        boxes(lines, removals, 0xff564b, 0.003)
        boxes(lines, conflicts, 0xff48cc, 0.003)
        if (!selection.positions().isEmpty()) {
            boxes(lines, linked, 0xc28aff, 0.008)
            boxes(lines, selected, selectionColor, 0.009)
            box(lines, selection.primary(), selection.primary(), 0xffca4f, 0.016)
        }
        if (volume != null) {
            val min = volume.min
            val max = volume.max
            LevelRenderer.renderLineBox(
                pose, lines, min.getX() - 0.02, min.getY() - 0.02, min.getZ() - 0.02,
                max.getX() + 1.02, max.getY() + 1.02, max.getZ() + 1.02, red, green, blue, 1f
            )
        }
        buffers.endBatch(RenderType.lines())
    }

    private fun boxes(lines: VertexConsumer, group: OutlineBoxes, color: Int, offset: Double) {
        group.prepare()
        for (i in 0..<group.size()) box(lines, group.min(i), group.max(i), color, offset)
    }

    private fun box(lines: VertexConsumer, min: Long, max: Long, color: Int, offset: Double) {
        LevelRenderer.renderLineBox(
            pose, lines, BlockPos.getX(min) - offset, BlockPos.getY(min) - offset,
            BlockPos.getZ(min) - offset, BlockPos.getX(max) + 1 + offset, BlockPos.getY(max) + 1 + offset,
            BlockPos.getZ(max) + 1 + offset,
            (color shr 16) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f, 1f
        )
    }
}
