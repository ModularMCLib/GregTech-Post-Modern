package com.modularmc.gtpm.api.multiblock.autobuild.plan

import net.minecraft.core.BlockPos

import it.unimi.dsi.fastutil.objects.ObjectArrayList

/** One clock for the whole selection. Shared cells count once, even when several patterns reference them. */
internal class ConstructionSchedule(plan: BatchPlan) {
	private val changes = ObjectArrayList<PlannedCell>()
	private val total: Int
	private val existing: Int
	private val interval: Int
	private val batches: Int
	private val partial: Boolean
	private var cursor = 0
	private var issued = 0
	private var built = 0

	init {
		var blocks = 0
		var present = 0
		var skipped = false
		for (merged in plan.mergedCells.values) {
			val target = merged.representative()
			if (target.action == CellAction.IGNORE_ANY) continue
			// An earlier structure can supply a shared cell that later structures see as KEEP.
			val change = merged.contributors.firstOrNull { it.changesWorld() }
			if (merged.conflict() || (target.action == CellAction.SKIP && target.observedState != target.blockState)) skipped = true
			if (!target.blockState.isAir) {
				blocks++
				if (change == null && target.observedState == target.blockState) present++
			}
			if (change == null) continue
			if (merged.conflict()) merged.contributors.filterTo(changes) { it.changesWorld() } else changes.add(change)
		}
		// A stable sort preserves the planner's order for dependent edits at the same position.
		changes.sortWith { a, b -> a.relativePos.distSqr(BlockPos.ZERO).compareTo(b.relativePos.distSqr(BlockPos.ZERO)) }
		total = blocks
		existing = present
		partial = skipped
		interval = if (total < 500) 1 else 10
		batches = if (total < 500) 10 else 5
	}

	val finished get() = cursor == changes.size
	val complete get() = finished && !partial && total > 0 && existing + built == total
	val progress get() = if (total == 0) 0f else minOf(existing + built, total).toFloat() / total

	/** Return work due now, including any backlog. Empty-space clears also spend the per-tick edit budget. */
	fun advance(elapsed: Long, accept: (PlannedCell) -> Unit) {
		if (elapsed < interval) return
		val completed = if (total == 0) 0L else existing.toLong() * batches / total
		val batch = minOf(completed + elapsed / interval, batches.toLong())
		val quota = (total * batch + batches / 2) / batches
		val start = cursor
		while (!finished && cursor - start < 4096) {
			val cell = changes[cursor]
			if (!cell.blockState.isAir) {
				if (batch < batches && existing + issued >= quota) break
				issued++
			}
			cursor++
			accept(cell)
		}
	}

	/** Failed transactions may have placed a prefix. Count only confirmed blocks and direction changes. */
	fun record(placed: Int, corrected: Int) {
		built += placed + corrected
	}

	private fun PlannedCell.changesWorld() = action == CellAction.PLACE || action == CellAction.UPDATE_DIRECTION || action == CellAction.CLEAR_FOR_AIR
}
