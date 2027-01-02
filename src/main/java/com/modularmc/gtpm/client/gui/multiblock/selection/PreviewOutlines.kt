package com.modularmc.gtpm.client.gui.multiblock.selection

import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.ShapeRenderer
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.BlockPos
import net.minecraft.gizmos.CuboidGizmo
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.util.ARGB
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.Shapes

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import it.unimi.dsi.fastutil.longs.LongCollection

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
	private val localCamera = CameraRenderState()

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

	fun add(pos: Long, cell: ResolvedStructure.Cell, showChanges: Boolean) {
		if (cell.conflict) {
			conflicts.add(pos)
		} else if (cell.demolitionTarget()) {
			removals.add(pos)
		} else {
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

	fun draw(selection: PreviewSelection, ports: Boolean, dragging: SelectionVolume?, mode: PreviewSelection.Mode) {
		if (dragging == null && selection.positions().isEmpty() && removals.isEmpty && conflicts.isEmpty && fills.isEmpty && replacements.isEmpty &&
			(!ports || hatches.isEmpty)
		) {
			return
		}
		val buffers = Minecraft.getInstance().renderBuffers().bufferSource()
		val volume = if (dragging == null) selection.volume() else dragging
		val color = if (dragging == null) {
			selectionColor
		} else {
			when (mode) {
				PreviewSelection.Mode.REPLACE -> selectionColor
				PreviewSelection.Mode.ADD -> 0x4bbaff
				PreviewSelection.Mode.TOGGLE -> 0xffa047
			}
		}
		val bounds = volume?.let { AABB.encapsulatingFullBlocks(it.min, it.max) }
		if (bounds != null) {
			val fill = DrawableGizmoPrimitives()
			val alpha = if (dragging == null) 0.09f else 0.24f
			CuboidGizmo(bounds.inflate(0.012), GizmoStyle.fill(ARGB.color(alpha, color)), false).emit(fill, 1f)
			fill.render(pose, buffers, localCamera, pose.last().pose())
			buffers.endBatch(RenderTypes.debugFilledBox())
		}
		val lines = buffers.getBuffer(RenderTypes.lines())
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
		if (bounds != null) outline(lines, bounds.inflate(0.02), color)
		buffers.endBatch(RenderTypes.lines())
	}

	private fun boxes(lines: VertexConsumer, group: OutlineBoxes, color: Int, offset: Double) {
		group.prepare()
		for (i in 0..<group.size()) box(lines, group.min(i), group.max(i), color, offset)
	}

	private fun box(lines: VertexConsumer, min: Long, max: Long, color: Int, offset: Double) {
		outline(lines, AABB.encapsulatingFullBlocks(BlockPos.of(min), BlockPos.of(max)).inflate(offset), color)
	}

	private fun outline(lines: VertexConsumer, bounds: AABB, color: Int) {
		ShapeRenderer.renderShape(pose, lines, Shapes.create(bounds), 0.0, 0.0, 0.0, ARGB.opaque(color), 2f)
	}
}
