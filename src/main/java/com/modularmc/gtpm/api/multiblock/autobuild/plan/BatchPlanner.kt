package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.data.RotationState
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ConstraintIds
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ConstraintLimit
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2IntMap
import it.unimi.dsi.fastutil.objects.Object2LongMaps
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet

import java.util.concurrent.ConcurrentHashMap

/** Resolves one deterministic session plan shared by the preview and executor. */
class BatchPlanner {
	/** Only empty-world plans without a player's material assignments are cached. */
	fun resolveCanonical(definition: MultiblockMachineDefinition, request: BatchRequest): BatchPlan {
		val key = CanonicalKey(definition, request.structures, request.noHatchMode, StructurePatternRegistry.generation())
		return canonicalPlans.computeIfAbsent(key) {
			resolve(definition, request, ResolutionContext(null, null, null, BlockPos.ZERO, CANONICAL_FRONT, CANONICAL_UP, canonical = true, unlimitedMaterials = true)).plan
		}
	}

	fun defaultStructureOptions(definition: MultiblockMachineDefinition, structureName: String): StructureRequest {
		val pattern = definition.getPattern(structureName)
		val repeats = pattern.getRepeatDescriptors()
		val repetitions = IntArrayList(repeats.size)
		for (repeat in repeats) repetitions.add(repeat.minimum)
		val tiers = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
		for ([group, candidates] in tierChoiceOptions(definition, structureName)) tiers[group] = candidates.first()
		var choices = PatternSelections.empty()
		for ((val path, val alternatives) in pattern.getChoiceDescriptors()) choices = choices.with(path, alternatives.first())
		return normalizeChoices(pattern, StructureRequest(structureName, repetitions, tiers, false, StructureOperation.BUILD, choices))
	}

	fun tierChoiceOptions(definition: MultiblockMachineDefinition, structureName: String) = CandidateExpansion.tierChoicesForPredicates(definition, definition.getPattern(structureName).getAllPredicates())

	/** Restrict selectable grades to the current branches and expanded repeats. */
	fun activeTierChoiceOptions(definition: MultiblockMachineDefinition, options: StructureRequest): Object2ObjectMap<String, ObjectList<ResourceLocation>> {
		val layout = definition.getPattern(options.structureName).expandLayout(options.repetitions.toIntArray(), options.choices)
		if (layout.rejections.isNotEmpty()) return Object2ObjectMaps.emptyMap()
		val predicates = layout.cells.stream().map { it.predicate }.distinct().collect(ObjectArrayList.toList())
		return CandidateExpansion.tierChoicesForPredicates(definition, predicates)
	}

	fun resolveControllerPreview(controller: MultiblockControllerMachine, request: BatchRequest): BatchPlan = resolve(controller.definition, request, ResolutionContext(controller, null)).plan

	fun resolveWorld(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest): BatchPlan = resolveBatch(controller, player, request).plan

	/** Keep the projection's origin and inventory, but do not treat the player's surroundings as the build site. */
	internal fun resolveUnbound(definition: MultiblockMachineDefinition, player: ServerPlayer, request: BatchRequest, origin: BlockPos, front: Direction, up: Direction) = resolvePlacement(
		definition,
		request,
		ResolutionContext(null, player, null, origin, front, up, canonical = false, unlimitedMaterials = false),
	)

	/** Inspect the selected world position before the terminal places the controller. */
	fun resolvePlacement(definition: MultiblockMachineDefinition, player: ServerPlayer, request: BatchRequest, anchor: BlockPos, frontFacing: Direction, upwardsFacing: Direction): BatchResolution = resolvePlacement(
		definition,
		request,
		ResolutionContext(null, player, player.level(), anchor, frontFacing, upwardsFacing, canonical = false, unlimitedMaterials = false),
	)

	private fun resolvePlacement(definition: MultiblockMachineDefinition, request: BatchRequest, context: ResolutionContext): BatchResolution {
		(val frontFacing, val upwardsFacing) = context
		val rotation = definition.rotationState
		val validFront = if (rotation == RotationState.NONE) frontFacing.axis.isHorizontal else rotation.test(frontFacing)
		// Horizontal controllers encode roll as a horizontal direction, which can equal the front.
		val validUp = if (definition.isAllowExtendedFacing) upwardsFacing.axis.isHorizontal else upwardsFacing == CANONICAL_UP
		if (!validFront || !validUp) return sharedFailure(request, problem(context.origin, "gtpm.structure.issue.orientation"))
		return resolve(definition, request, context)
	}

	fun resolveBatch(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest): BatchResolution = resolveBatch(controller, player, request, controller.frontFacing)

	/** A directionless controller cannot store the selected rotation in its own block state. */
	internal fun resolveBatch(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, front: Direction): BatchResolution {
		if (controller.level !== player.level()) {
			return sharedFailure(
				request,
				problem(controller.blockPos, "gtpm.multiblock.autobuild.invalid_target_level"),
			)
		}
		return resolve(controller.definition, request, ResolutionContext(controller, player, front))
	}

	private fun resolve(definition: MultiblockMachineDefinition, request: BatchRequest, context: ResolutionContext): BatchResolution = try {
		resolveChecked(definition, request, context)
	} catch (exception: ArithmeticException) {
		GTPM.LOGGER.error("Automatic-build material count overflow for {}", definition.id, exception)
		sharedFailure(request, problem(context.worldPos(), COUNT_OVERFLOW))
	}

	private fun resolveChecked(definition: MultiblockMachineDefinition, request: BatchRequest, context: ResolutionContext): BatchResolution {
		val order = Object2IntLinkedOpenHashMap<String>()
		for ([index, name] in definition.structureOrder.withIndex()) order[name] = index
		val builds = ObjectOpenHashSet<String>()
		val removals = ObjectOpenHashSet<String>()
		val grades = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
		for (options in request.structures) {
			if (options.mode == StructureOperation.DEMOLISH) {
				removals.add(options.structureName)
				continue
			}
			builds.add(options.structureName)
			for ([group, id] in options.tierChoices) {
				val previous = grades.putIfAbsent(group, id)
				if (previous != null && previous != id) {
					return sharedFailure(
						request,
						problem(context.worldPos(), TIER_SELECTION_CONFLICT, group),
					)
				}
			}
		}

		val pending = ObjectArrayList<PendingStructure>(request.structures.size)
		val ids = ConstraintIds()
		val materialKeys = ObjectLinkedOpenHashSet<MaterialKey>()
		for (options in request.structures) {
			val name = options.structureName
			val problems = ObjectArrayList<BuildProblem>()
			val requirements = ObjectArrayList<ConstraintLimit>()
			var cells = ObjectList.of<UnresolvedCell>()
			val known = order.containsKey(name)
			if (!known) {
				problems.add(problem(context.worldPos(), UNKNOWN_STRUCTURE, name))
			} else {
				val pattern = definition.getPattern(name)
				if (options.flipMode && !definition.isAllowFlip) {
					problems.add(problem(context.worldPos(), FLIP_NOT_ALLOWED))
				}
				if (options.mode == StructureOperation.BUILD) {
					if (context.controller == null && !context.canonical && !pattern.getSourceDefinition().orientation.accepts(context.frontFacing, options.flipMode)) {
						return sharedFailure(request, problem(context.origin, "gtpm.structure.issue.orientation"))
					}
					validateDependencies(definition, name, builds, removals, problems, context.worldPos())
				}
				if (problems.isEmpty()) {
					cells = CandidateExpansion.expandStructure(definition, pattern, options, context, ids, requirements, problems)
					if (context.canonical || options.mode == StructureOperation.BUILD) {
						CandidateExpansion.validateTierChoices(definition, options, cells, problems, context.worldPos())
					}
				}
			}
			pending.add(PendingStructure(options, if (known) options.repetitions else IntList.of(), cells, requirements, problems))
		}

		pending.sortWith(executionComparator(order))
		for ((val options, val cells) in pending) {
			if (options.mode == StructureOperation.DEMOLISH) continue
			for (cell in cells) for (candidate in cell.candidates) candidate.materialKey?.let(materialKeys::add)
		}
		val materials = MaterialAllocation.create(request.materialSources, materialKeys, context, builds.isNotEmpty())
		val demolitionPlans = ObjectArrayList<StructurePlan>(removals.size)
		val buildPlans = ObjectArrayList<StructurePlan>(builds.size)
		for (structure in pending) {
			val plan = StructurePlanner.resolveStructure(definition, structure, request.noHatchMode, request.scope, context, materials)
			if (structure.options.mode == StructureOperation.DEMOLISH) demolitionPlans.add(plan) else buildPlans.add(plan)
		}

		val merged = PlanAssembly.mergeCells(demolitionPlans, buildPlans)
		val allocations = materials.resolveAllocations(demolitionPlans, buildPlans)
		val fingerprint = PlanAssembly.fingerprint(demolitionPlans, buildPlans, merged, materials.sourceFingerprints(), allocations)
		return BatchResolution(BatchPlan(demolitionPlans, buildPlans, merged, ObjectList.of(), fingerprint), allocations)
	}

	private fun sharedFailure(request: BatchRequest, problem: BuildProblem): BatchResolution {
		val demolitions = ObjectArrayList<StructurePlan>()
		val builds = ObjectArrayList<StructurePlan>()
		for (options in request.structures) {
			val plan = StructurePlan(
				options.structureName,
				options.mode,
				options.repetitions,
				options.flipMode,
				ObjectList.of(),
				Object2LongMaps.emptyMap(),
				ObjectList.of(problem),
			)
			if (options.mode == StructureOperation.DEMOLISH) demolitions.add(plan) else builds.add(plan)
		}
		val plan = BatchPlan(demolitions, builds, Object2ObjectMaps.emptyMap(), ObjectList.of(problem), PlanAssembly.FINGERPRINT_OFFSET)
		return BatchResolution(plan, Object2ObjectMaps.emptyMap())
	}

	private fun executionComparator(order: Object2IntMap<String>): Comparator<PendingStructure> = compareBy<PendingStructure> { it.options.mode != StructureOperation.DEMOLISH }.thenBy {
		val index = order.getOrDefault(it.options.structureName, Int.MAX_VALUE)
		if (it.options.mode == StructureOperation.DEMOLISH) -index else index
	}

	private fun validateDependencies(definition: MultiblockMachineDefinition, name: String, builds: ObjectSet<String>, removals: ObjectSet<String>, problems: ObjectList<BuildProblem>, pos: BlockPos?) {
		for (dependency in definition.getRequiredStructures(name)) {
			if (dependency !in builds) problems.add(problem(pos, MISSING_DEPENDENCY, name, dependency))
			if (dependency in removals) problems.add(problem(pos, DEPENDENCY_MODE_CONFLICT, dependency))
		}
	}

	@JvmRecord
	data class ResolutionContext(val controller: MultiblockControllerMachine?, val player: ServerPlayer?, val level: Level?, val origin: BlockPos, val frontFacing: Direction, val upwardsFacing: Direction, val canonical: Boolean, val unlimitedMaterials: Boolean) {
		@JvmOverloads
		constructor(controller: MultiblockControllerMachine, player: ServerPlayer?, front: Direction = controller.frontFacing) : this(
			controller,
			player,
			controller.level,
			controller.blockPos,
			front,
			controller.upwardsFacing,
			false,
			player == null,
		)

		fun worldPos(): BlockPos? = if (canonical) null else origin
	}

	private data class CanonicalKey(val definition: MultiblockMachineDefinition, val structures: ObjectList<StructureRequest>, val noHatchMode: Boolean, val generation: Long)

	@TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant("repetition_count_mismatch", "Structure %1\$s requires %2\$d repetition counts, but received %3\$d.", [Translation(MinecraftLocale.ZH_CN, "结构 %1\$s 需要 %2\$d 个重复段数值，但收到了 %3\$d 个。")]),
			Variant("repetition_out_of_range", "Repetition count %2\$d for section %1\$d is outside [%3\$d, %4\$d].", [Translation(MinecraftLocale.ZH_CN, "重复段 %1\$d 的数值 %2\$d 超出范围 [%3\$d, %4\$d]。")]),
		],
	)
	@JvmRecord
	data class PendingStructure(val options: StructureRequest, val repetitions: IntList, val cells: ObjectList<UnresolvedCell>, val requirements: ObjectList<ConstraintLimit>, val problems: ObjectList<BuildProblem>)

	companion object {
		@field:Trans(source = "Automatic-build material counts exceeded the supported range.", translations = [Translation(MinecraftLocale.ZH_CN, "自动搭建材料数量超出支持范围。")])
		private const val COUNT_OVERFLOW = "gtpm.multiblock.autobuild.count_overflow"

		@field:Trans(source = "Tier group %s has conflicting selections.", translations = [Translation(MinecraftLocale.ZH_CN, "等级组 %s 存在冲突选择。")])
		private const val TIER_SELECTION_CONFLICT = "gtpm.multiblock.autobuild.tier_selection_conflict"

		@field:Trans(source = "Unknown multiblock structure: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "未知多方块结构：%s。")])
		private const val UNKNOWN_STRUCTURE = "gtpm.multiblock.autobuild.unknown_structure"

		@field:Trans(source = "This multiblock does not support flipped auto-build.", translations = [Translation(MinecraftLocale.ZH_CN, "该多方块不支持翻转自动搭建。")])
		private const val FLIP_NOT_ALLOWED = "gtpm.multiblock.autobuild.flip_not_allowed"

		@field:Trans(source = "Structure %1\$s requires selected build structure %2\$s.", translations = [Translation(MinecraftLocale.ZH_CN, "结构 %1\$s 需要同时选择搭建结构 %2\$s。")])
		private const val MISSING_DEPENDENCY = "gtpm.multiblock.autobuild.missing_dependency"

		@field:Trans(source = "Required structure %s cannot be built and demolished in the same batch.", translations = [Translation(MinecraftLocale.ZH_CN, "必需结构 %s 不能在同一批次中同时搭建和拆除。")])
		private const val DEPENDENCY_MODE_CONFLICT = "gtpm.multiblock.autobuild.dependency_mode_conflict"

		@JvmField val CANONICAL_FRONT = Direction.NORTH

		@JvmField val CANONICAL_UP = Direction.NORTH
		private val canonicalPlans = ConcurrentHashMap<CanonicalKey, BatchPlan>()

		init {
			StructurePatternRegistry.addReloadListener(canonicalPlans::clear)
		}

		@JvmStatic
		fun problem(pos: BlockPos?, translationKey: String, vararg args: Any?) = BuildProblem(pos, Component.translatable(translationKey, *args))

		@JvmStatic
		fun position(pos: BlockPos?): String = pos?.toShortString() ?: "?"

		/** Restore selections at the input boundary and drop descendants of replaced slots and chains. */
		@JvmStatic
		fun normalizeChoices(pattern: MultiBlockPattern, request: StructureRequest): StructureRequest {
			val saved = request.choices
			var selected = PatternSelections.empty()
			for ((val parameter, val minimum, val maximum) in pattern.getMeasurements()) {
				val key = "@measure:$parameter"
				val value = saved[key]?.toIntOrNull()?.takeIf { it in minimum..maximum } ?: pattern.getCompiledPattern().layout.defaultMeasurement(parameter)
				selected = selected.with(key, value.toString())
			}
			val descriptors = pattern.getChoiceDescriptors()
			for ([id, path, alternatives] in descriptors) {
				val branch = saved[path] ?: saved[id] ?: continue
				if (branch in alternatives) selected = selected.with(path, branch)
			}
			val repetitions = request.repetitions.toIntArray()
			while (true) {
				val layout = pattern.expandLayout(repetitions, selected)
				var next = selected
				val active = ObjectOpenHashSet<String>()
				for (key in selected.keys) {
					if (key.startsWith("@measure:") || descriptors.any { it.path == key }) active.add(key)
				}
				for ([path, descriptor] in layout.choices) {
					val branch = saved[path] ?: selected[path] ?: continue
					if (branch in descriptor.alternatives) {
						next = next.with(path, branch)
						active.add(path)
					}
				}
				val changedParents = ObjectArrayList<String>()
				for ([path, descriptor, selection] in layout.moduleChoices) {
					if (changedParents.any { path.startsWith("$it/") }) continue
					val value = saved[path]?.takeIf { it in descriptor.candidates } ?: selection
					next = next.with(path, value)
					active.add(path)
					if (value != selection) changedParents.add(path)
				}
				for ([path, descriptor] in layout.repeats) {
					if (changedParents.any { path.startsWith("$it/") }) continue
					val key = "$path#repeat"
					val encoded = saved[key] ?: continue
					val value = encoded.toIntOrNull() ?: continue
					if (value in descriptor.minimum..descriptor.maximum) {
						next = next.with(key, encoded)
						active.add(key)
					}
				}
				for (key in next.keys) if (key !in active) next = next.without(key)
				if (next === selected) {
					return StructureRequest(
						request.structureName,
						request.repetitions,
						request.tierChoices,
						request.flipMode,
						request.mode,
						next,
					)
				}
				selected = next
			}
		}
	}
}
