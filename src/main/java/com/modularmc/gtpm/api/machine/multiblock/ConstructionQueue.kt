package com.modularmc.gtpm.api.machine.multiblock

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.preview.ConstructionBounds
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.common.network.ConstructionAudience
import com.modularmc.gtpm.common.team.machine.canBuild
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

/** Only the server thread owns a job. The world and inventory contain every committed slice at tick boundaries. */
@EventBusSubscriber(modid = GTPM.MOD_ID)
internal object ConstructionQueue {
	private const val CHECK_BUDGET_NANOS = 10_000_000L

	@field:EnUS("Construction is already in progress at this controller.")
	@field:ZhCN("该主机正在施工。")
	const val BUSY = "gtpm.multiblock.autobuild.construction_busy"

	private val jobs = Reference2ObjectOpenHashMap<MultiblockControllerMachine, Construction>()

	fun active(controller: MultiblockControllerMachine) = jobs.containsKey(controller)

	/** Automatic formation may wait only for the named structure being assembled on this server thread. */
	@JvmStatic
	fun isBuilding(controller: MultiblockControllerMachine, name: String) = jobs[controller]?.isBuilding(name) == true

	fun start(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, plan: BatchPlan, expectedFingerprint: Long? = null, placementFront: Direction? = null, finish: (BatchResult) -> Unit) {
		val range = if (placementFront == null) BatchExecutor.BOUND_RANGE_SQUARED else BatchExecutor.PLACEMENT_RANGE_SQUARED
		val pos = controller.blockPos
		val failure = BatchExecutor.validateTarget(controller, player, range) ?: when {
			active(controller) -> problem(pos, BUSY)
			plan.demolitionPlans.isNotEmpty() || (expectedFingerprint != null && plan.fingerprint != expectedFingerprint) -> problem(pos, BatchExecutor.STALE_PLAN)
			!canBuild(player, controller, StructureOperation.BUILD) -> problem(pos, "gtpm.multiblock.autobuild.permission_denied", pos.toShortString())
			else -> null
		}
		if (failure != null) return finish(BatchExecutor.failAll(plan, failure))
		if (plan.sharedProblems.isNotEmpty()) return finish(BatchExecutor.failAll(plan, plan.sharedProblems))

		val job = Construction(controller, player, request, plan, placementFront ?: controller.frontFacing, range, finish)
		jobs[controller] = job
		job.show()
	}

	@JvmStatic
	@SubscribeEvent
	fun tick(event: ServerTickEvent.Post) {
		if (jobs.isEmpty()) return
		// Large final checks share the remaining time after the due placement slices.
		val deadlineNanos = System.nanoTime() + CHECK_BUDGET_NANOS
		// Placement callbacks may enqueue a different controller.
		for (job in jobs.values.toTypedArray()) {
			if (job.level.server !== event.server) continue
			val result = try {
				job.advance(deadlineNanos) ?: continue
			} catch (exception: RuntimeException) {
				GTPM.LOGGER.error("Construction failed at {}", job.controller.blockPos, exception)
				job.failure(problem(job.controller.blockPos, "gtpm.multiblock.autobuild.execution_failed"))
			}
			jobs.remove(job.controller)
			job.close()
			job.show(result)
			try {
				job.finish(result)
			} catch (exception: RuntimeException) {
				GTPM.LOGGER.error("Could not report construction result at {}", job.controller.blockPos, exception)
			}
		}
	}

	@JvmStatic
	@SubscribeEvent
	fun unload(event: LevelEvent.Unload) {
		if (event.level !is ServerLevel) return
		jobs.values.removeIf { job ->
			if (job.level !== event.level) return@removeIf false
			job.close()
			true
		}
	}
}

private class Construction(val controller: MultiblockControllerMachine, private val player: ServerPlayer, private val request: BatchRequest, plan: BatchPlan, private val front: Direction, private val range: Double, val finish: (BatchResult) -> Unit) : AutoCloseable {
	val level: ServerLevel = player.serverLevel()
	private val start = level.gameTime
	private val patternGeneration = generation()
	private val initialFront = controller.frontFacing
	private val up = controller.upwardsFacing
	private val creative = player.isCreative
	private val order = plan.buildPlans
	private val schedule = ConstructionSchedule(plan)
	private val bounds = ConstructionBounds.of(plan.mergedCells.values.asSequence().filter { it.representative().action != CellAction.IGNORE_ANY }.map { it.relativePos }).at(controller.blockPos)
	private val audience = ConstructionAudience(level)
	private val stages = order.associateTo(Object2ObjectLinkedOpenHashMap(order.size)) { it.structureName to Stage(it) }
	private var checks: ConstructionChecks? = null

	private class Stage(val plan: StructurePlan) {
		val slice = ObjectArrayList<PlannedCell>()
		var placed = 0
		var removed = 0
		var problems = plan.problems

		fun result(error: BuildProblem? = null): StructureResult {
			val failures = if (error == null || problems.isNotEmpty()) problems else ObjectList.of(error)
			return StructureResult(plan.structureName, plan.mode, failures.isEmpty(), placed, removed, failures)
		}
	}

	fun isBuilding(name: String) = stages[name]?.problems?.isEmpty() == true

	fun advance(deadlineNanos: Long): BatchResult? {
		BatchExecutor.validateTarget(controller, player, range)?.let { return failure(it) }
		if (!player.isAlive || player.hasDisconnected() || player.isCreative != creative || patternGeneration != generation() ||
			controller.frontFacing != initialFront || controller.upwardsFacing != up
		) {
			return failure(problem(controller.blockPos, BatchExecutor.STALE_PLAN))
		}
		val elapsed = level.gameTime - start
		val previous = schedule.progress
		if (checks == null) {
			placeDue(elapsed)
			if (schedule.finished || stages.values.none { it.problems.isEmpty() }) {
				val results = stages.values.mapTo(ObjectArrayList(order.size)) { it.result() }
				checks = ConstructionChecks(controller, results, request, order, front)
			}
		} else if (!canBuild(player, controller, StructureOperation.BUILD)) {
			return failure(problem(controller.blockPos, "gtpm.multiblock.autobuild.permission_denied", controller.blockPos.toShortString()))
		}
		checks?.advance(deadlineNanos)?.let { return it }
		if (previous != schedule.progress || (elapsed > 0 && elapsed % 10L == 0L)) show()
		return null
	}

	private fun placeDue(elapsed: Long) {
		schedule.advance(elapsed) { cell ->
			val stage = stages.getValue(cell.structureName)
			if (stage.problems.isEmpty()) stage.slice.add(cell)
		}
		for (stage in stages.values) {
			if (stage.slice.isEmpty) continue
			val result = BatchExecutor.executeStructure(controller, player, request, stage.plan, range, stage.slice)
			stage.placed += result.placed
			stage.removed += result.removed
			stage.problems = result.problems
			val corrected = if (result.success) stage.slice.count { it.action == CellAction.UPDATE_DIRECTION } else 0
			schedule.record(result.placed, corrected)
			stage.slice.clear()
		}
	}

	override fun close() {
		checks?.close()
	}

	fun failure(error: BuildProblem) = BatchResult.of(stages.values.mapTo(ObjectArrayList(order.size)) { it.result(error) })

	fun show(result: BatchResult? = null) {
		try {
			when {
				result == null -> audience.show(bounds, ConstructionPhase.BUILDING, minOf(schedule.progress, 0.999f))
				result.status == BatchStatus.SUCCESS && schedule.complete -> audience.show(bounds, ConstructionPhase.COMPLETE, 1f)
				else -> audience.hide()
			}
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Could not synchronize construction frame at {}", controller.blockPos, exception)
		}
	}
}
