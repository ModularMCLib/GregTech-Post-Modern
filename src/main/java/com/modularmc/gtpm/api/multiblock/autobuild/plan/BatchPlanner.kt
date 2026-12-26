package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.GTPM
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
@TransVariants(
	keyPrefix = "gtpm.multiblock.autobuild",
	value = [
		Variant(
			id = "invalid_legacy_options",
			source = "The legacy auto-build options are invalid.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "旧版自动搭建选项无效。")],
		), Variant(
			id = "invalid_reservation",
			source = "The material source returned an invalid reservation.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "材料来源返回了无效预留。")],
		), Variant(
			id = "repetition_count_mismatch",
			source = "Structure %1\$s requires %2\$d repetition counts, but received %3\$d.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "结构 %1\$s 需要 %2\$d 个重复段数值，但收到了 %3\$d 个。")],
		), Variant(
			id = "repetition_out_of_range",
			source = "Repetition count %2\$d for section %1\$d is outside [%3\$d, %4\$d].",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重复段 %1\$d 的数值 %2\$d 超出范围 [%3\$d, %4\$d]。")],
		), Variant(
			id = "tier_selection_conflict",
			source = "Tier group %s has conflicting selections.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "等级组 %s 存在冲突选择。")],
		), Variant(
			id = "dependency_mode_conflict",
			source = "Required structure %s cannot be built and demolished in the same batch.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "必需结构 %s 不能在同一批次中同时搭建和拆除。")],
		), Variant(
			id = "flip_not_allowed",
			source = "This multiblock does not support flipped auto-build.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "该多方块不支持翻转自动搭建。")],
		), Variant(
			id = "missing_dependency",
			source = "Structure %1\$s requires selected build structure %2\$s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "结构 %1\$s 需要同时选择搭建结构 %2\$s。")],
		), Variant(
			id = "unknown_structure",
			source = "Unknown multiblock structure: %s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "未知多方块结构：%s。")],
		),
	],
)
class BatchPlanner {
	/** Only empty-world plans without a player's material assignments are cached. */
	fun resolveCanonical(definition: MultiblockMachineDefinition, request: BatchRequest): BatchPlan {
		val key = CanonicalKey(definition, request.structures, request.noHatchMode, StructurePatternRegistry.generation())
		return canonicalPlans.computeIfAbsent(key) {
			resolve(definition, request, ResolutionContext(null, null, null, BlockPos.ZERO, CANONICAL_FRONT, CANONICAL_UP, true, true)).plan
		}
	}

	fun defaultStructureOptions(definition: MultiblockMachineDefinition, structureName: String): StructureRequest {
		val pattern = definition.getPattern(structureName)
		val repeats = pattern.getRepeatDescriptors()
		val repetitions = IntArrayList(repeats.size)
		for (repeat in repeats) repetitions.add(repeat.minimum)
		val tiers = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
		for ((group, candidates) in tierChoiceOptions(definition, structureName)) tiers[group] = candidates.first()
		var choices = PatternSelections.empty()
		for (choice in pattern.getChoiceDescriptors()) choices = choices.with(choice.path, choice.alternatives.first())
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

	/** Resolve a build against an empty controller position chosen by the client. */
	fun resolvePlacement(definition: MultiblockMachineDefinition, player: ServerPlayer, request: BatchRequest, anchor: BlockPos, frontFacing: Direction, upwardsFacing: Direction): BatchResolution = resolve(
		definition,
		request,
		ResolutionContext(null, player, player.level(), anchor, frontFacing, upwardsFacing, false, false),
	)

	fun resolveBatch(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest): BatchResolution {
		if (controller.level !== player.level()) {
			return sharedFailure(
				request,
				problem(controller.blockPos, "gtpm.multiblock.autobuild.invalid_target_level"),
			)
		}
		return resolve(controller.definition, request, ResolutionContext(controller, player))
	}

	private fun resolve(definition: MultiblockMachineDefinition, request: BatchRequest, context: ResolutionContext): BatchResolution = try {
		resolveChecked(definition, request, context)
	} catch (exception: ArithmeticException) {
		GTPM.LOGGER.error("Automatic-build material count overflow for {}", definition.id, exception)
		sharedFailure(request, problem(context.worldPos(), "gtpm.multiblock.autobuild.count_overflow"))
	}

	private fun resolveChecked(definition: MultiblockMachineDefinition, request: BatchRequest, context: ResolutionContext): BatchResolution {
		val order = Object2IntLinkedOpenHashMap<String>()
		for ((index, name) in definition.structureOrder.withIndex()) order.put(name, index)
		val builds = ObjectOpenHashSet<String>()
		val removals = ObjectOpenHashSet<String>()
		val grades = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
		for (options in request.structures) {
			if (options.mode == StructureOperation.DEMOLISH) {
				removals.add(options.structureName)
				continue
			}
			builds.add(options.structureName)
			for ((group, id) in options.tierChoices) {
				val previous = grades.putIfAbsent(group, id)
				if (previous != null && previous != id) {
					return sharedFailure(
						request,
						problem(context.worldPos(), "gtpm.multiblock.autobuild.tier_selection_conflict", group),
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
				problems.add(problem(context.worldPos(), "gtpm.multiblock.autobuild.unknown_structure", name))
			} else {
				if (options.flipMode && !definition.isAllowFlip) {
					problems.add(problem(context.worldPos(), "gtpm.multiblock.autobuild.flip_not_allowed"))
				}
				if (options.mode == StructureOperation.BUILD) {
					validateDependencies(definition, name, builds, removals, problems, context.worldPos())
				}
				if (problems.isEmpty()) {
					cells = CandidateExpansion.expandStructure(definition, definition.getPattern(name), options, context, ids, requirements, problems)
					if (context.canonical || options.mode == StructureOperation.BUILD) {
						CandidateExpansion.validateTierChoices(definition, options, cells, problems, context.worldPos())
					}
				}
			}
			pending.add(PendingStructure(options, if (known) options.repetitions else IntList.of(), cells, requirements, problems))
		}

		pending.sortWith(executionComparator(order))
		for (structure in pending) {
			if (structure.options.mode == StructureOperation.DEMOLISH) continue
			for (cell in structure.cells) for (candidate in cell.candidates) candidate.materialKey?.let(materialKeys::add)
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
			if (dependency !in builds) problems.add(problem(pos, "gtpm.multiblock.autobuild.missing_dependency", name, dependency))
			if (dependency in removals) problems.add(problem(pos, "gtpm.multiblock.autobuild.dependency_mode_conflict", dependency))
		}
	}

	@JvmRecord
	data class ResolutionContext(val controller: MultiblockControllerMachine?, val player: ServerPlayer?, val level: Level?, val origin: BlockPos, val frontFacing: Direction, val upwardsFacing: Direction, val canonical: Boolean, val unlimitedMaterials: Boolean) {
		constructor(controller: MultiblockControllerMachine, player: ServerPlayer?) : this(
			controller,
			player,
			controller.level,
			controller.blockPos,
			controller.frontFacing,
			controller.upwardsFacing,
			false,
			player == null,
		)

		fun worldPos(): BlockPos? = if (canonical) null else origin
	}

	private data class CanonicalKey(val definition: MultiblockMachineDefinition, val structures: ObjectList<StructureRequest>, val noHatchMode: Boolean, val generation: Long)

	@JvmRecord
	data class PendingStructure(val options: StructureRequest, val repetitions: IntList, val cells: ObjectList<UnresolvedCell>, val requirements: ObjectList<ConstraintLimit>, val problems: ObjectList<BuildProblem>)

	companion object {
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
			for (measurement in pattern.getMeasurements()) {
				val key = "@measure:${measurement.parameter}"
				val value = saved[key]?.toIntOrNull()?.takeIf { it in measurement.minimum..measurement.maximum } ?: measurement.minimum
				selected = selected.with(key, value.toString())
			}
			val descriptors = pattern.getChoiceDescriptors()
			for (choice in descriptors) {
				val branch = saved[choice.path] ?: saved[choice.id] ?: continue
				if (branch in choice.alternatives) selected = selected.with(choice.path, branch)
			}
			val repetitions = request.repetitions.toIntArray()
			while (true) {
				val layout = pattern.expandLayout(repetitions, selected)
				var next = selected
				val active = ObjectOpenHashSet<String>()
				for (key in selected.keys) {
					if (key.startsWith("@measure:") || descriptors.any { it.path == key }) active.add(key)
				}
				for (choice in layout.choices) {
					val branch = saved[choice.path] ?: selected[choice.path] ?: continue
					if (branch in choice.descriptor.alternatives) {
						next = next.with(choice.path, branch)
						active.add(choice.path)
					}
				}
				val changedParents = ObjectArrayList<String>()
				for (instance in layout.moduleChoices) {
					if (changedParents.any { instance.path.startsWith("$it/") }) continue
					val value = saved[instance.path]?.takeIf { it in instance.descriptor.candidates } ?: instance.selection
					next = next.with(instance.path, value)
					active.add(instance.path)
					if (value != instance.selection) changedParents.add(instance.path)
				}
				for (instance in layout.repeats) {
					if (changedParents.any { instance.path.startsWith("$it/") }) continue
					val key = "${instance.path}#repeat"
					val encoded = saved[key] ?: continue
					val value = encoded.toIntOrNull() ?: continue
					if (value in instance.descriptor.minimum..instance.descriptor.maximum) {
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
