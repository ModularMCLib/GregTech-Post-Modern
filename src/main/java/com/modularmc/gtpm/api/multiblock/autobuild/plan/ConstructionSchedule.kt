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
	private var cursor = 0
	private var issued = 0
	private var built = 0

	init {
		var blocks = 0
		var present = 0
		for (merged in plan.mergedCells.values) {
			val target = merged.representative()
			if (target.action == CellAction.IGNORE_ANY) continue
			if (!target.blockState.isAir) {
				blocks++
				if (merged.contributors.none { it.changesWorld() } && target.observedState == target.blockState) present++
			}
			for (cell in merged.contributors) {
				if (cell.changesWorld()) changes.add(cell)
			}
		}
		// A stable sort preserves the planner's order for dependent edits at the same position.
		changes.sortWith { a, b -> a.relativePos.distSqr(BlockPos.ZERO).compareTo(b.relativePos.distSqr(BlockPos.ZERO)) }
		total = blocks
		existing = present
		interval = if (total < 500) 1 else 10
		batches = if (total < 500) 10 else 5
	}

	val finished get() = cursor == changes.size
	val progress get() = if (total == 0) 0f else (existing + built).toFloat() / total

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
