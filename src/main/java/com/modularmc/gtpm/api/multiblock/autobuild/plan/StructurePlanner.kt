package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.block.property.GTBlockStateProperties.UPWARDS_FACING
import com.modularmc.gtpm.api.data.RotationState
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.position
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.PendingStructure
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.ResolutionContext
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ResolvedCandidate
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.Object2LongMaps
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList

object StructurePlanner {
	@JvmStatic
	fun resolveStructure(definition: MultiblockMachineDefinition, pending: PendingStructure, noHatchMode: Boolean, scope: BuildScope, context: ResolutionContext, materials: MaterialAllocation): StructurePlan {
		val options = pending.options
		val problems = ObjectArrayList(pending.problems)
		fun plan(cells: ObjectList<PlannedCell> = ObjectList.of(), counts: Object2LongMap<MaterialKey> = Object2LongMaps.emptyMap()) = StructurePlan(options.structureName, options.mode, pending.repetitions, options.flipMode, cells, counts, problems)

		// World access failures prevent execution but still allow previewing the requested geometry.
		if (problems.any { it.preventsPreview }) return plan()
		val building = options.mode == StructureOperation.BUILD
		var cells = materials.applyVirtualWorld(pending.cells)
		if (!context.canonical && context.controller != null) {
			StructureCellMatcher(context.controller, options.structureName, options.flipMode, context.frontFacing).use { matcher ->
				if (!building) return plan(demolition(cells, scope, matcher)).also(materials::applyPlan)
				cells = retainMatchingStates(cells, matcher)
			}
		}
		val solver = CandidateSearch(noHatchMode && building, materials, building, context.canonical, scope)
		val worldProblems = problems.size
		val selected = solver.solve(cells, pending.requirements, problems)
		if (problems.size != worldProblems) return plan()

		val planned = ObjectArrayList<PlannedCell>(selected.size)
		val counts = Object2LongLinkedOpenHashMap<MaterialKey>()
		for ([index, selection] in selected.withIndex()) {
			val [cell, candidate] = selection
			val observed = cell.observedState
			var action = resolveAction(definition, building, cell, candidate)
			var target = candidate.state
			if (observed != null && (building || action == CellAction.CONTROLLER)) {
				action = scope.restrict(cell.relativePos, observed, target, action)
				target = when (action) {
					CellAction.KEEP -> observed
					CellAction.CONTROLLER -> if (context.controller != null) observed else controllerState(definition, context, target)
					CellAction.UPDATE_DIRECTION -> MultiBlockPattern.applyDirectionalState(observed, checkNotNull(cell.requiredDirection))
					else -> target
				}
			}
			val keys = cell.candidates.distinctOptions { it.materialKey }
			val states = cell.candidates.distinctOptions { if (it.any) null else it.state }
			(val key = materialKey, val blockInfo, val tierGroups, val limits) = candidate
			val ids: ObjectList<String> = if (limits.isEmpty()) ObjectList.of() else ObjectImmutableList(Array(limits.size) { limits[it].id })
			if (action == CellAction.PLACE && key != null) counts.addTo(key, 1L)
			planned.add(
				PlannedCell(
					cell.structureName, cell.cellKey, cell.relativePos, cell.worldPos, target, observed,
					blockInfo.withState(target), action, cell.predicate, states, cell.requiredDirection,
					keys, key, tierGroups, ids,
					cells[index].candidates.any { it.hatch },
				),
			)
		}
		if (building && worldProblems == 0) {
			materials.commitStructure(planned)?.let {
				problems.add(problem(it.worldPos, "gtpm.multiblock.autobuild.missing_material", position(it.worldPos)))
			}
		}
		return plan(planned, counts).also(materials::applyPlan)
	}

	/** Keep candidate order without allocating a set for a fixed block. */
	private inline fun <T : Any> ObjectList<ResolvedCandidate>.distinctOptions(select: (ResolvedCandidate) -> T?): ObjectList<T> {
		if (size == 1) return select(first())?.let { ObjectList.of(it) } ?: ObjectList.of()
		return ObjectImmutableList(mapNotNullTo(ObjectLinkedOpenHashSet(size), select))
	}

	/** An unoccupied anchor still needs the real controller state for projection and placement. */
	private fun controllerState(definition: MultiblockMachineDefinition, context: ResolutionContext, state: BlockState): BlockState {
		val rotation = definition.rotationState
		if (rotation == RotationState.NONE) return state
		val target = state.setValue(rotation.property, context.frontFacing)
		return if (target.hasProperty(UPWARDS_FACING)) target.setValue(UPWARDS_FACING, context.upwardsFacing) else target
	}

	/** Preserve unbound properties such as a bus facing only if the original rule accepts the installed state. */
	private fun retainMatchingStates(cells: ObjectList<UnresolvedCell>, matcher: StructureCellMatcher): ObjectList<UnresolvedCell> {
		var result = cells
		for (i in cells.indices) {
			val cell = cells[i]
			val observed = cell.observedState ?: continue
			if (observed.isAir || cell.relativePos == BlockPos.ZERO || cell.candidates.any { it.state == observed }) continue
			val match = cell.candidates.indexOfFirst { observed.block === it.state.block }
			if (match < 0 || !matcher.matches(checkNotNull(cell.worldPos), cell.predicate)) continue
			val candidates = ObjectArrayList(cell.candidates)
			val candidate = candidates[match]
			candidates[match] = candidate.copy(state = observed, blockInfo = candidate.blockInfo.withState(observed), any = false)
			if (result === cells) result = ObjectArrayList(cells)
			result[i] = cell.withCandidates(candidates)
		}
		return result
	}

	/** Demolition uses the original predicate, independent of build grades, hatch preferences and material sources. */
	private fun demolition(cells: ObjectList<UnresolvedCell>, scope: BuildScope, matcher: StructureCellMatcher): ObjectList<PlannedCell> {
		val planned = ObjectArrayList<PlannedCell>(cells.size)
		for (cell in cells) {
			(val relativePos, val worldPos, val observed = observedState, val predicate) = cell
			if (observed == null || observed.isAir) continue
			val action = if (relativePos == BlockPos.ZERO) {
				CellAction.CONTROLLER
			} else {
				if (!matcher.matches(checkNotNull(worldPos), predicate)) continue
				scope.restrict(relativePos, observed, observed, CellAction.DEMOLISH_CANDIDATE)
			}
			planned.add(
				PlannedCell(
					cell.structureName, cell.cellKey, relativePos, worldPos, observed, observed,
					PlannedBlockInfo.from(observed), action, predicate, ObjectList.of(observed), cell.requiredDirection,
					ObjectList.of(), null, ObjectList.of(), ObjectList.of(),
					observed.hasBlockEntity() && CandidateExpansion.isHatch(observed.block),
				),
			)
		}
		return planned
	}

	private fun resolveAction(definition: MultiblockMachineDefinition, building: Boolean, cell: UnresolvedCell, candidate: ResolvedCandidate): CellAction {
		val observed = cell.observedState
		return when {
			candidate.any -> CellAction.IGNORE_ANY
			cell.relativePos == BlockPos.ZERO && candidate.state.block === definition.block -> CellAction.CONTROLLER
			!building -> if (candidate.state.isAir) CellAction.KEEP else CellAction.DEMOLISH_CANDIDATE
			candidate.state.isAir -> if (observed == null || observed.isAir) CellAction.KEEP else CellAction.CLEAR_FOR_AIR
			observed != null && matchesCandidateDomain(cell, candidate, observed) -> CellAction.KEEP
			canUpdateDirection(cell, candidate) -> CellAction.UPDATE_DIRECTION
			else -> CellAction.PLACE
		}
	}

	@JvmStatic
	fun matchesCandidateDomain(cell: UnresolvedCell, candidate: ResolvedCandidate, observed: BlockState): Boolean = observed == candidate.state && cell.requiredDirection?.let {
		MultiBlockPattern.matchesDirectionalState(observed, it)
	} != false

	@JvmStatic
	fun canUpdateDirection(cell: UnresolvedCell, candidate: ResolvedCandidate): Boolean {
		val observed = cell.observedState ?: return false
		val direction = cell.requiredDirection ?: return false
		if (observed.block !== candidate.state.block) return false
		val corrected = MultiBlockPattern.applyDirectionalState(observed, direction)
		return corrected != observed && corrected == candidate.state
	}
}
