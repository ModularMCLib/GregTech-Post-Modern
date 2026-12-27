package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.PartAbility
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.autobuild.BlockCategories
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.position
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.ResolutionContext
import com.modularmc.gtpm.api.multiblock.pattern.constraint.PatternConstraintEvaluator
import com.modularmc.gtpm.api.multiblock.pattern.constraint.PatternRequirement
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.structurepredicate.AlternativePredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.PartPredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternObservation
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.PredicateRule
import com.modularmc.gtpm.api.multiblock.structurepredicate.RestrictedPredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.StructurePredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.StructurePreviewConstraint

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.SectionPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

import java.util.function.Function

object CandidateExpansion {
	fun tierChoicesForPredicates(definition: MultiblockMachineDefinition, predicates: ObjectList<PatternPredicate>): Object2ObjectMap<String, ObjectList<ResourceLocation>> {
		val problems = ObjectArrayList<BuildProblem>()
		val ids = ConstraintIds()
		val encountered = Object2ObjectLinkedOpenHashMap<String, ObjectLinkedOpenHashSet<ResourceLocation>>()
		for (predicate in predicates) {
			val candidates = resolveCandidates(
				definition, predicate, BatchPlanner.CANONICAL_FRONT, BatchPlanner.CANONICAL_UP, false, ids, problems, null, null,
			)
			check(problems.isEmpty()) { problems.first().message.string }
			for (candidate in candidates) {
				for (group in candidate.tierGroups) {
					encountered.getOrPut(group) { ObjectLinkedOpenHashSet() }.add(BuiltInRegistries.BLOCK.getKey(candidate.state.block))
				}
			}
		}
		val result = Object2ObjectLinkedOpenHashMap<String, ObjectList<ResourceLocation>>()
		for ((group, candidates) in encountered) {
			val ordered = ObjectArrayList<ResourceLocation>(candidates.size)
			BlockCategories.getBlocks(group)?.let { blocks ->
				for (block in blocks) {
					val id = BuiltInRegistries.BLOCK.getKey(block)
					if (candidates.remove(id)) ordered.add(id)
				}
			}
			ordered.addAll(candidates)
			result[group] = ObjectImmutableList(ordered)
		}
		return Object2ObjectMaps.unmodifiable(result)
	}

	@field:Trans(source = "Invalid layout for structure %s: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "结构 %s 的布局无效：%s。")])
	private const val INVALID_LAYOUT = "gtpm.multiblock.autobuild.invalid_layout"

	fun expandStructure(definition: MultiblockMachineDefinition, pattern: MultiBlockPattern, options: StructureRequest, context: ResolutionContext, ids: ConstraintIds, requirements: ObjectList<ConstraintLimit>, problems: ObjectList<BuildProblem>): ObjectList<UnresolvedCell> {
		val layout = try {
			pattern.expandLayout(options.repetitions.toIntArray(), options.choices)
		} catch (exception: IllegalArgumentException) {
			problems.add(problem(context.worldPos(), INVALID_LAYOUT, options.structureName, exception.message))
			return ObjectList.of()
		}
		for (rejection in layout.rejections) {
			problems.add(problem(context.worldPos(), INVALID_LAYOUT, options.structureName, rejection.message))
		}
		if (problems.isNotEmpty()) return ObjectList.of()
		val dismantling = !context.canonical && options.mode == StructureOperation.DEMOLISH
		if (!dismantling) {
			for (rule in PatternConstraintEvaluator.requirements(pattern.getSourceDefinition(), layout)) {
				requirements.add(ConstraintLimit(rule, ids.id(rule), rule.minimum, rule.maximum, -1, -1, -1))
			}
		}
		val cells = ObjectArrayList<UnresolvedCell>(layout.cells.size)
		val minimumDepth = layout.minimum(PatternAxis.DEPTH)
		var unavailable: BuildProblem? = null
		for (cell in layout.cells) {
			val predicate = cell.predicate
			if (dismantling && (predicate.isAny() || predicate.isAir())) continue
			val relative = pattern.getActualRelativeOffset(cell.width, cell.height, cell.depth, context.frontFacing, context.upwardsFacing, options.flipMode)
			val pos = context.worldPos()?.offset(relative)
			val observed = pos?.let {
				val level = context.level ?: return@let Blocks.AIR.defaultBlockState()
				val failure = when {
					level.isOutsideBuildHeight(it) -> "outside_build_height"
					!level.chunkSource.hasChunk(SectionPos.blockToSectionCoord(it.x), SectionPos.blockToSectionCoord(it.z)) -> "unloaded"
					else -> null
				}
				if (failure == null) {
					level.getBlockState(it)
				} else {
					if (unavailable == null) unavailable = BuildProblem(it, Component.translatable("gtpm.multiblock.autobuild.$failure", position(it)), false)
					null
				}
			}
			if (dismantling && (observed == null || observed.isAir)) continue
			val candidates = if (dismantling) {
				ObjectList.of()
			} else {
				resolveCandidates(
					definition, predicate, context.frontFacing, context.upwardsFacing, options.flipMode, ids, problems, pos, layout,
				)
			}
			for (limit in requirements) {
				val requirement = limit.key as PatternRequirement
				if (requirement.scope != "all" && requirement.scope !in cell.scopes) continue
				val matchesCell = requirement.fact == "token:${cell.token}" || requirement.fact in predicate.facts
				for (candidate in candidates) {
					if (matchesCell || requirement.fact in candidate.observation.facts) candidate.limits.add(limit)
				}
			}
			val direction = resolveDirection(predicate, context.frontFacing, context.upwardsFacing, options.flipMode)
			cells.add(UnresolvedCell(options.structureName, PatternCellKey(cell), relative, pos, observed, cell.depth - minimumDepth, predicate, candidates, direction))
		}
		unavailable?.let(problems::add)
		return cells
	}

	fun resolveCandidates(definition: MultiblockMachineDefinition, predicate: PatternPredicate, front: Direction, up: Direction, flipped: Boolean, ids: ConstraintIds, problems: ObjectList<BuildProblem>, pos: BlockPos?, layout: PatternLayout?): ObjectList<ResolvedCandidate> {
		if (predicate.isAny()) return ObjectList.of(ResolvedCandidate.wildcard())
		val options = Candidates(resolveDirection(predicate, front, up, flipped), ids)
		for (simple in predicate.limited) options.rule(simple)
		for (simple in predicate.common) options.rule(simple)
		for (structure in predicate.structurePatternPredicates) options.structure(structure, definition, layout)
		if (predicate.hasAir() && options.states.keys.none { it.isAir }) options.air(ObjectList.of())
		val result = options.finish()
		if (result.isEmpty()) problems.add(problem(pos, "gtpm.multiblock.autobuild.no_candidate", position(pos)))
		return result
	}

	/** One candidate set per predicate. Limits are shared by identity, including nested alternatives. */
	private class Candidates(private val direction: Direction?, private val ids: ConstraintIds) {
		val states = Object2ObjectLinkedOpenHashMap<BlockState, Candidate>()
		private var next = 0

		fun air(limits: ObjectList<ConstraintLimit>) {
			add(MultiblockBlockInfo.EMPTY, limits, false, false, ObjectSet.of()) { PatternObservation.of(it.isAir) }
		}

		fun rule(simple: PredicateRule, inherited: ObjectList<ConstraintLimit> = ObjectList.of()) {
			if (simple.isAny()) return
			val limits = ObjectArrayList<ConstraintLimit>(inherited.size + 1)
			limits.addAll(inherited)
			limits.add(ConstraintLimit(simple, ids.id(simple), simple.minCount, simple.maxCount, simple.minLayerCount, simple.maxLayerCount, simple.previewCount))
			val alternatives = simple.alternatives
			if (alternatives != null) {
				for (child in alternatives.limited) rule(child, limits)
				for (child in alternatives.common) rule(child, limits)
				return
			}
			if (simple.isAir()) return air(limits)
			val representative = simple.blockInfo.get()
			val observer = simple.candidateObserver ?: Function<BlockState, PatternObservation> { PatternObservation.of(true) }
			val choices = simple.candidateStates()
			val groups = tierGroups(choices) { it.block }
			for (state in choices) {
				val info = if (representative != null && (
						representative.blockState == state ||
							(simple.previewStates == null && representative.blockState.block === state.block)
						)
				) {
					representative
				} else {
					MultiblockBlockInfo(state)
				}
				add(info, limits, false, choices.size > 1, groups, observer)
			}
		}

		fun structure(predicate: StructurePredicate, definition: MultiblockMachineDefinition, layout: PatternLayout?, inherited: ObjectList<ConstraintLimit> = ObjectList.of()) {
			when (predicate) {
				is RestrictedPredicate -> {
					val constraint = StructurePreviewConstraint(
						predicate,
						predicate.minCount,
						predicate.maxCount,
						predicate.minCountByLayer,
						predicate.maxCountByLayer,
						predicate.previewCount,
					)
					val limits = ObjectArrayList<ConstraintLimit>(inherited.size + 1)
					limits.add(ids.limit(constraint))
					limits.addAll(inherited)
					structure(predicate.predicate, definition, layout, limits)
				}

				is AlternativePredicate -> for (child in predicate.previewAlternatives(definition, layout)) structure(child, definition, layout, inherited)

				else -> for (choice in predicate.previewChoices(definition)) {
					val limits = choice.constraints.mapTo(ObjectArrayList(), ids::limit)
					limits.addAll(inherited)
					val groups = tierGroups(choice.candidates) { it.blockState.block }
					for (info in choice.candidates) add(info, limits, predicate is PartPredicate, choice.candidates.size > 1, groups, choice.observer)
				}
			}
		}

		private fun add(info: MultiblockBlockInfo, limits: ObjectList<ConstraintLimit>, part: Boolean, replaceable: Boolean, tierGroups: ObjectSet<String>, observer: Function<BlockState, PatternObservation>) {
			val order = next++
			var state = info.blockState
			if (direction != null && !state.isAir) {
				state = MultiBlockPattern.applyDirectionalState(state, direction)
				if (!MultiBlockPattern.matchesDirectionalState(state, direction)) return
			}
			val observation = observer.apply(state)
			if (!observation.matched) return
			val hatch = part || isHatch(state.block)
			val priority = if (hatch) {
				2
			} else if (replaceable) {
				1
			} else {
				0
			}
			val category = BlockCategories.getCategory(state.block)
			val groups = if (!hatch && category != null && category in tierGroups) ObjectList.of(category) else ObjectList.of<String>()
			val existing = states[state]
			if (existing == null) {
				states[state] = Candidate(PlannedBlockInfo.from(info).withState(state), ObjectArrayList(limits), hatch, groups, priority, order, observation)
				return
			}
			for (limit in limits) if (existing.limits.none { it.key === limit.key }) existing.limits.add(limit)
			if (priority < existing.priority) states[state] = Candidate(existing.info, existing.limits, hatch, groups, priority, order, existing.observation)
		}

		fun finish(): ObjectList<ResolvedCandidate> = states.values.mapTo(ObjectArrayList(states.size)) { candidate ->
			val stack = candidate.info.itemStack()
			val key = if (stack.isEmpty || stack.`is`(Items.AIR)) null else MaterialKey.of(stack)
			ResolvedCandidate(
				candidate.info.blockState(), candidate.info, candidate.limits, candidate.hatch, candidate.groups,
				candidate.priority * next + candidate.order, key, false, candidate.observation,
			)
		}
	}

	/** A category is selectable only when the predicate offers at least two distinct blocks of that category. */
	private inline fun <T> tierGroups(choices: ObjectList<T>, block: (T) -> Block): ObjectSet<String> {
		if (choices.size < 2) return ObjectSet.of()
		val first = Object2ObjectOpenHashMap<String, Block>()
		val groups = ObjectOpenHashSet<String>()
		for (choice in choices) {
			val value = block(choice)
			val group = BlockCategories.getCategory(value) ?: continue
			val previous = first.putIfAbsent(group, value)
			if (previous != null && previous !== value) groups.add(group)
		}
		return groups
	}

	private fun resolveDirection(predicate: PatternPredicate, front: Direction, up: Direction, flipped: Boolean) = predicate.relativeDirection?.getRelative(front, up, flipped) ?: predicate.fixedDirection

	fun isHatch(block: Block) = PartAbility.values().any { it.isApplicable(block) }

	@field:Trans(source = "Block %1\$s is not a candidate of tier group %2\$s in structure %3\$s.", translations = [Translation(MinecraftLocale.ZH_CN, "方块 %1\$s 不是结构 %3\$s 中等级组 %2\$s 的候选。")])
	private const val TIER_CANDIDATE_INVALID = "gtpm.multiblock.autobuild.tier_candidate_invalid"

	@field:Trans(source = "The tier selection removed every candidate at pattern cell %s.", translations = [Translation(MinecraftLocale.ZH_CN, "等级选择移除了样式单元 %s 的全部候选。")])
	private const val TIER_DOMAIN_EMPTY = "gtpm.multiblock.autobuild.tier_domain_empty"

	fun validateTierChoices(definition: MultiblockMachineDefinition, options: StructureRequest, cells: ObjectList<UnresolvedCell>, problems: ObjectList<BuildProblem>, pos: BlockPos?) {
		val selections = Object2ObjectLinkedOpenHashMap(options.tierChoices)
		for (cell in cells) {
			for (candidate in cell.candidates) {
				for (group in candidate.tierGroups) selections.putIfAbsent(group, BuiltInRegistries.BLOCK.getKey(candidate.state.block))
			}
		}
		if (selections.isEmpty()) return
		val declared = tierChoicesForPredicates(definition, definition.getPattern(options.structureName).getAllPredicates())
		for ((group, id) in selections) {
			if (declared[group]?.contains(id) != true) {
				problems.add(problem(pos, TIER_CANDIDATE_INVALID, id.toString(), group, options.structureName))
			}
		}
		if (problems.isNotEmpty()) return
		for (index in cells.indices) {
			val cell = cells[index]
			if (cell.candidates.none { it.tierGroups.isNotEmpty() }) continue
			val filtered = cell.candidates.filterTo(ObjectArrayList()) { candidate ->
				candidate.tierGroups.all { selections[it] == BuiltInRegistries.BLOCK.getKey(candidate.state.block) }
			}
			if (filtered.isEmpty() && !cell.predicate.isAny()) {
				problems.add(problem(cell.worldPos, TIER_DOMAIN_EMPTY, cell.cellKey.toString()))
			} else {
				cells[index] = cell.withCandidates(filtered)
			}
		}
	}

	@TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant("outside_build_height", "Target position is outside the world's build height: %s.", [Translation(MinecraftLocale.ZH_CN, "目标位置超出世界可建造高度：%s。")]),
			Variant("unsupported_liquid_candidate", "Liquid candidate is not supported: %s.", [Translation(MinecraftLocale.ZH_CN, "暂不支持流体候选：%s。")]),
		],
	)
	@JvmRecord
	data class UnresolvedCell(
		val structureName: String,
		val cellKey: PatternCellKey,
		val relativePos: BlockPos,
		// Canonical previews have no level or world position.
		val worldPos: BlockPos?,
		val observedState: BlockState?,
		val layer: Int,
		val predicate: PatternPredicate,
		val candidates: ObjectList<ResolvedCandidate>,
		val requiredDirection: Direction?,
	) {
		fun withCandidates(replacement: ObjectList<ResolvedCandidate>) = copy(candidates = ObjectImmutableList(replacement))
		fun withObservedState(observed: BlockState?) = copy(observedState = observed)
	}

	@JvmRecord
	data class ResolvedCandidate(val state: BlockState, val blockInfo: PlannedBlockInfo, val limits: ObjectList<ConstraintLimit>, val hatch: Boolean, val tierGroups: ObjectList<String>, val order: Int, val materialKey: MaterialKey?, val any: Boolean, val observation: PatternObservation) {
		companion object {
			@JvmStatic
			fun wildcard(): ResolvedCandidate {
				val air = Blocks.AIR.defaultBlockState()
				return ResolvedCandidate(air, PlannedBlockInfo.from(air), ObjectArrayList(), false, ObjectList.of(), 0, null, true, PatternObservation.of(true))
			}
		}
	}

	private class Candidate(val info: PlannedBlockInfo, val limits: ObjectList<ConstraintLimit>, val hatch: Boolean, val groups: ObjectList<String>, val priority: Int, val order: Int, val observation: PatternObservation)

	@JvmRecord
	data class ConstraintLimit(val key: Any, val id: String, val min: Int, val max: Int, val layerMin: Int, val layerMax: Int, val previewCount: Int)

	class ConstraintIds {
		private val ids = Reference2ObjectOpenHashMap<Any, String>()

		// Runtime matching shares counters between value-equal structure predicates.
		private val predicates = Object2ObjectOpenHashMap<StructurePredicate, StructurePredicate>()

		internal fun id(key: Any) = ids.getOrPut(key) { "constraint_${ids.size}" }

		internal fun limit(constraint: StructurePreviewConstraint): ConstraintLimit {
			val key = predicates.getOrPut(constraint.key) { constraint.key }
			return ConstraintLimit(
				key,
				id(key),
				constraint.minCount.orElse(-1),
				constraint.maxCount.orElse(-1),
				constraint.minCountByLayer.orElse(-1),
				constraint.maxCountByLayer.orElse(-1),
				constraint.previewCount.orElse(-1),
			)
		}
	}

	@JvmRecord
	data class SelectedCell(val cell: UnresolvedCell, val candidate: ResolvedCandidate)
}
