package com.modularmc.gtpm.api.machine.multiblock

import com.modularmc.gtpm.api.multiblock.MultiblockWorldSavedData
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlan
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternCheckSession
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternDiagnostic
import com.modularmc.gtpm.api.multiblock.scheduling.FormationExecutors

import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Checks the selected layouts in build order. Only the current candidate can own live read subscriptions. */
internal class ConstructionChecks(private val controller: MultiblockControllerMachine, private val results: ObjectList<StructureResult>, request: BatchRequest, private val plans: ObjectList<StructurePlan>, private val front: Direction) : AutoCloseable {
	private val options = request.structures.associateByTo(Object2ObjectOpenHashMap(request.structures.size)) { it.structureName }
	private val noHatchMode = request.noHatchMode
	private val versions = LongArray(results.size)
	private var index = 0
	private var pending: Attempt? = null

	private data class Attempt(val pattern: MultiBlockPattern, val session: PatternCheckSession)

	/** A synchronous batch supplies no deadline and finishes on its caller's stack. */
	fun advance(deadlineNanos: Long = 0L): BatchResult? {
		val resumedAt = index
		while (index < results.size) {
			val result = results[index]
			if (result.success && result.mode == StructureOperation.BUILD) {
				val checked = check(result, plans[index], deadlineNanos) ?: return null
				close()
				results[index] = checked
				if (deadlineNanos != 0L && checked.success && index < results.lastIndex) {
					versions[index] = controller.getMultiblockState(result.structureName).changeVersion
				}
			}
			index++
		}
		// Earlier layouts are already indexed. An edit while a later layout was pending invalidates that result.
		for (i in 0 until resumedAt) {
			val result = results[i]
			if (result.success && controller.getMultiblockState(result.structureName).changeVersion != versions[i]) results[i] = result.stale()
		}
		return BatchResult.of(results)
	}

	private fun check(result: StructureResult, plan: StructurePlan, deadlineNanos: Long): StructureResult? {
		// Validation also visits air and ignored cells, even on a nearly complete refill.
		val sliced = deadlineNanos != 0L && plan.cells.size >= 500
		if (sliced && System.nanoTime() - deadlineNanos >= 0) return null
		val name = plan.structureName
		val state = controller.getMultiblockState(name)
		(val pattern, val session) = pending ?: run {
			val pattern = controller.getPattern(name)
			val selection = options.getValue(name)
			if (selection.repetitions.size != pattern.getRepeatDescriptors().size) return result.mismatch(plan)
			val check = pattern.beginExactCheck(state, front, controller.upwardsFacing, selection.flipMode, selection.repetitions.toIntArray(), selection.choices)
			Attempt(pattern, check).also { pending = it }
		}
		val matched = if (sliced) {
			if (controller.getPattern(name) !== pattern || !session.isSourceCurrent()) return result.stale()
			val executor = FormationExecutors.get((state.world as ServerLevel).server).formation.executor()
			if (!session.advanceUntil(executor, deadlineNanos)) return null
			if (controller.getPattern(name) !== pattern || !session.isSourceCurrent()) return result.stale()
			session.matched()
		} else {
			session.finish()
		}
		if (controller.commitStructure(session.state, matched)) return result
		// A shell can be complete while its controller still reports the missing hatches.
		if (!noHatchMode || matched || state.matchResult !== session.state.matchResult) return result.mismatch(plan)
		val failures = state.matchResult?.diagnostics
		if (failures.isNullOrEmpty() || !failures.all { it.isOmittedHatch(plan) }) return result.mismatch(plan)
		if (ConstructionQueue.isBuilding(controller, name)) {
			MultiblockWorldSavedData.getOrCreate(state.world as ServerLevel).onShellBuilt(state, controller)
		}
		return result
	}

	private fun StructureResult.mismatch(plan: StructurePlan) = if (plan.cells.any { it.action == CellAction.SKIP }) this else failed(problem(controller.blockPos, STRUCTURE_CHECK_FAILED, structureName))

	private fun StructureResult.stale() = failed(problem(controller.blockPos, BatchExecutor.STALE_PLAN))

	private fun StructureResult.failed(error: BuildProblem) = StructureResult(structureName, mode, false, placed, removed, ObjectArrayList(problems).also { it.add(error) })

	private fun PatternDiagnostic.isOmittedHatch(plan: StructurePlan): Boolean {
		val candidates = issue?.minimumCandidates?.invoke()
		return if (candidates != null) {
			candidates.isNotEmpty() && candidates.all { CandidateExpansion.isHatch(it.block) }
		} else {
			plan.cells.any { it.worldPos == world && it.hatchReplaceable && it.action == CellAction.IGNORE_ANY }
		}
	}

	override fun close() {
		pending?.session?.close()
		pending = null
	}

	companion object {
		@field:EnUS("Auto-built structure failed final pattern check: %s.")
		@field:ZhCN("自动搭建后的结构检查失败：%s。")
		private const val STRUCTURE_CHECK_FAILED = "gtpm.multiblock.autobuild.structure_check_failed"
	}
}
