package com.modularmc.gtpm.api.multiblock.pattern.preparation

import com.modularmc.gtpm.api.block.ActiveBlock
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart
import com.modularmc.gtpm.api.multiblock.MultiblockState
import com.modularmc.gtpm.api.multiblock.error.PatternStringError
import com.modularmc.gtpm.api.multiblock.error.StructureIssue
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternCoordinate
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternDiagnostic
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternMatchCache
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternMatchResult
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternWork
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternConstraint
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.config.GTPMConfigHolder

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.longs.Long2ObjectArrayMap
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongArrays
import it.unimi.dsi.fastutil.longs.LongComparator
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.longs.LongSet
import it.unimi.dsi.fastutil.longs.LongSets
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLists
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet

/** Keeps world-owned objects on the caller thread while publishing an independent worker input. */
class PatternPreparation private constructor(
	private val pattern: MultiBlockPattern,
	private val layout: PatternLayout,
	private val target: MultiblockState,
	private val center: BlockPos,
	private val front: Direction,
	private val up: Direction,
	private val flipped: Boolean,
	private val save: Boolean,
	private val repetitions: IntArray,
	private val selections: Object2ObjectMap<String, String>,
	private val captures: Array<CapturedPatternCell>,
	private val capturedBlocks: CapturedPatternBlocks,
	private val compiler: PreparedRuleCompiler,
	private val configFlags: Int,
	val input: PreparedPatternInput,
) {
	private var confirmed: Array<PreparedGroupContribution>? = null
	private val dependencyCells by lazy(LazyThreadSafetyMode.NONE) {
		val index = Long2ObjectOpenHashMap<IntArrayList>()
		for (cell in captures.indices) {
			for (position in captures[cell].dependencies) index.computeIfAbsent(position) { IntArrayList() }.add(cell)
		}
		index
	}

	/** Restores an evaluated selection once. Matching and position observers are never executed here. */
	fun apply(result: PreparedPatternResult): MultiblockState = PatternWork { apply(this, result) }.finish()

	internal suspend fun apply(work: PatternWork<*>, result: PreparedPatternResult): MultiblockState {
		val state = MultiblockState(target.world, target.controllerPos, target.structureName)
		state.lastController = target.lastController
		state.inheritReadTracking(target)
		state.clean()
		state.isNeededFlip = flipped
		val facts = state.facts
		val instances = Object2IntOpenHashMap<String>()
		for ([key, value] in selections) if (key.endsWith("#repeat")) instances[key.removeSuffix("#repeat")] = value.toInt()
		facts.set("pattern.choices", selections)
		facts.set("pattern.instance_repetitions", instances)
		facts.set("pattern.repetitions", repetitions.copyOf())
		facts.set("pattern.width", layout.size(PatternAxis.WIDTH))
		facts.set("pattern.height", layout.size(PatternAxis.HEIGHT))
		facts.set("pattern.depth", layout.size(PatternAxis.DEPTH))

		var lastEffectCell = -1
		for ([cell, leaf, renderMask, slot] in result.effects) {
			work.checkpoint()
			val [position, block, entity] = captures[cell]
			if (lastEffectCell != cell) {
				state.updateCached(position, layout.predicate(cell), block!!, entity)
				lastEffectCell = cell
			}
			if (leaf >= 0) compiler.applyLeaf(leaf, state)
			if (renderMask) facts.getOrCreate("renderMask") { LongOpenHashSet() }.add(position.asLong())
			slot?.let { name ->
				val slots: Long2ObjectArrayMap<ObjectSet<String>> = facts.getOrCreate("slots") { Long2ObjectArrayMap() }
				slots.computeIfAbsent(position.asLong()) { ObjectOpenHashSet() }.add(name)
			}
		}
		compiler.restoreCounts(result, state)
		for ([fact, count] in result.factCounts) facts.addFactCount(fact, count)
		facts.ensureScopes(ObjectArrayList.wrap(result.scopes))
		for ([scope, fact, count] in result.scopedCounts) facts.addScopedCount(scope, fact, count)
		for ((val key, val reference) in result.properties) facts.set(key, compiler.value(reference))
		val cache = if (result.matched) PatternMatchCache(pattern, layout, center, front, up, flipped, repetitions.copyOf(), selections) else null
		var matchedPositions = 0
		// The terminal captures a single layout into a private, empty state, including failed positions.
		if (work.sliced) state.cache = target.cache
		if (result.accepted.isNotEmpty()) {
			val ioMap = facts.getOrCreate("ioMap") { Long2ObjectOpenHashMap<IO?>(result.accepted.size) }
			for ([index, observation, io] in result.accepted) {
				work.checkpoint()
				val [position, block, entity, part] = captures[index]
				val predicate = layout.predicate(index)
				state.updateCached(position, predicate, block!!, entity)
				state.io = decodeIO(io)
				if (!work.sliced) state.addPosCache(position)
				if (!predicate.isAny()) {
					matchedPositions++
					if (part != null) facts.getOrCreate("parts") { ObjectOpenHashSet<IMultiPart>() }.add(part)
				}
				pattern.saveMatch(facts, state, predicate, position, save)
				if (block.block is ActiveBlock) facts.getOrCreate("vaBlocks") { LongOpenHashSet() }.add(position.asLong())
				ioMap[position.asLong()] = state.io
				cache?.add(state, layout.cells[index], compiler.restore(observation))
			}
		}
		// Search attempts share reads with other candidates. Keep only this layout's own frontier.
		if (!work.sliced) {
			for ((val dependencies) in captures) {
				for (dependency in dependencies) state.cache.add(dependency)
			}
		}
		captures.getOrNull(result.lastCell)?.let { [position, block, entity] ->
			val predicate = layout.predicate(result.lastCell)
			if (block == null) state.update(position, predicate) else state.updateCached(position, predicate, block, entity)
			state.io = decodeIO(result.lastIO)
		}
		val diagnostics = ObjectArrayList<PatternDiagnostic>(result.problems.size)
		for (problem in result.problems) {
			(val cell, val position, val missingFact, val difference) = problem
			val capture = captures.getOrNull(cell)
			val diagnostic = PatternDiagnostic(
				problem.path,
				problem.repeatPath,
				PatternCoordinate(problem.depth, problem.height, problem.width),
				BlockPos.of(position),
				capturedBlocks[position]?.block,
				problem.expected,
				missingFact,
				difference,
			)
			val described = when (problem.kind) {
				PreparedProblemKind.PREDICATE, PreparedProblemKind.MIXED -> {
					val predicate = layout.predicate(cell)
					state.updateCached(capture!!.position, predicate, capture.block!!, capture.entity)
					predicate.diagnose(state, diagnostic)
				}

				PreparedProblemKind.UNLOADED -> diagnostic.copy(issue = StructureIssue.unloaded(diagnostic))

				PreparedProblemKind.ORIENTATION -> diagnostic.copy(issue = StructureIssue.condition(diagnostic, StructureIssue.text("orientation")))

				PreparedProblemKind.SHARED -> diagnostic.copy(issue = StructureIssue.shared(diagnostic))

				PreparedProblemKind.MINIMUM -> diagnostic.copy(issue = compiler.minimumIssue(problem, state))

				PreparedProblemKind.CONSTRAINT -> diagnostic.copy(issue = StructureIssue.count(diagnostic, if (difference > 0) StructureIssue.Count.MINIMUM else StructureIssue.Count.MAXIMUM, Component.translatable(missingFact), problem.limit, problem.actual))
			}
			diagnostics.add(described)
		}
		val match = PatternMatchResult(result.matched, facts, ObjectLists.unmodifiable(diagnostics), matchedPositions)
		facts.set("pattern.diagnostics", match.diagnostics)
		state.matchResult = match
		if (cache != null) {
			confirmed = result.contributions
			if (confirmed != null) cache.preparation = this
			state.matchCache = cache
		}
		state.setError(if (result.matched) null else PatternStringError("gtpm.multiblock.pattern.error.constraint"))
		target.applyMatch(state)
		return target
	}

	companion object {
		/** Returns null before world capture if any runtime is not one of the explicitly adapted built-ins. */
		@JvmStatic
		fun prepare(
			pattern: MultiBlockPattern,
			definition: PatternDefinition,
			layout: PatternLayout,
			target: MultiblockState,
			center: BlockPos,
			front: Direction,
			up: Direction,
			flipped: Boolean,
			save: Boolean,
			repetitions: IntArray,
			selections: Object2ObjectMap<String, String>,
			previous: PatternPreparation? = null,
			changed: LongSet = LongSets.emptySet(),
			bounds: PatternLayout = layout,
			collection: PatternWorldCollection? = null,
		): PatternPreparation? = PatternWork {
			prepare(this, pattern, definition, layout, target, center, front, up, flipped, save, repetitions, selections, previous, changed, bounds, collection)
		}.finish()

		internal suspend fun prepare(
			work: PatternWork<*>,
			pattern: MultiBlockPattern,
			definition: PatternDefinition,
			layout: PatternLayout,
			target: MultiblockState,
			center: BlockPos,
			front: Direction,
			up: Direction,
			flipped: Boolean,
			save: Boolean,
			repetitions: IntArray,
			selections: Object2ObjectMap<String, String>,
			previous: PatternPreparation? = null,
			changed: LongSet = LongSets.emptySet(),
			bounds: PatternLayout = layout,
			collection: PatternWorldCollection? = null,
		): PatternPreparation? {
			if (layout.rejections.isNotEmpty()) return null
			layout.packedCells.forEachPredicate { predicate ->
				work.checkpoint()
				if (!PreparedRuleCompiler.trusted(predicate)) return null
			}
			val flags = if (GTPMConfigHolder.INSTANCE.machines.enableResearch) 2 else 0
			val reusable = previous?.takeIf {
				changed.isNotEmpty() && it.confirmed != null && it.pattern === pattern && it.layout === layout && it.target.world === target.world &&
					it.target.controllerPos == target.controllerPos && it.target.structureName == target.structureName &&
					it.center == center && it.front == front && it.up == up && it.flipped == flipped && it.save == save &&
					it.repetitions.contentEquals(repetitions) && it.selections == selections && it.configFlags == flags &&
					!changed.contains(target.controllerPos.asLong()) && it.compiler.nodeCount <= maxOf(4096, layout.cells.size * 32)
			}
			val affected = BooleanArray(layout.cells.size) { reusable == null }
			if (reusable != null) {
				val changedPositions = changed.iterator()
				while (changedPositions.hasNext()) {
					val cells = reusable.dependencyCells[changedPositions.nextLong()] ?: continue
					for (index in cells.indices) affected[cells.getInt(index)] = true
				}
			}
			var hasAffectedCells = false
			for (affectedCell in affected) {
				if (affectedCell) {
					hasAffectedCells = true
					break
				}
			}
			val width = pattern.getActualRelativeOffset(1, 0, 0, front, up, flipped)
			val height = pattern.getActualRelativeOffset(0, 1, 0, front, up, flipped)
			val depth = pattern.getActualRelativeOffset(0, 0, 1, front, up, flipped)
			fun position(x: Int, y: Int, z: Int): BlockPos = BlockPos(center.x + x * width.x + y * height.x + z * depth.x, center.y + x * width.y + y * height.y + z * depth.y, center.z + x * width.z + y * height.z + z * depth.z)
			fun cellPosition(index: Int) = position(layout.width(index), layout.height(index), layout.depth(index))
			val positions = if (work.sliced) null else Array(layout.cells.size, ::cellPosition)
			val blocks = if (reusable != null && !hasAffectedCells) reusable.capturedBlocks else CapturedPatternBlocks(reusable?.capturedBlocks)
			fun record(pos: BlockPos) {
				target.recordRead(pos)
				target.addPosCache(pos)
			}
			fun capture(pos: BlockPos, refresh: Boolean = false) {
				if (!refresh && blocks[pos.asLong()] != null) return
				record(pos)
				if (collection != null) {
					blocks[pos.asLong()] = collection.read(target, pos)
					return
				}
				val loaded = target.world.isLoaded(pos)
				val block = if (loaded) target.world.getBlockState(pos) else null
				blocks[pos.asLong()] = CapturedPatternBlock(block, if (block?.hasBlockEntity() == true) target.world.getBlockEntity(pos) else null)
			}
			// Section locality affects capture only; the instruction array retains declared layout order.
			// Every reused frontier is subscribed by the new attempt before it consumes the old input.
			reusable?.capturedBlocks?.registerReads(target)
			// A construction check visits one fixed layout. Read it in slices without sorting the entire volume.
			val refreshed = LongOpenHashSet()
			if (positions != null) {
				refreshed.ensureCapacity(positions.size)
				for (index in positions.indices) if (affected[index]) refreshed.add(positions[index].asLong())
				val orderedPositions = refreshed.toLongArray()
				LongArrays.quickSort(orderedPositions, READ_ORDER)
				for (packed in orderedPositions) capture(BlockPos.of(packed), true)
			}
			if (work.sliced) target.recordRead(target.controllerPos) else record(target.controllerPos)
			val scratch = MultiblockState(target.world, target.controllerPos, target.structureName)
			scratch.lastController = target.lastController
			scratch.inheritReadTracking(target)
			scratch.clean()
			scratch.isNeededFlip = flipped
			scratch.facts.set("pattern.width", bounds.size(PatternAxis.WIDTH))
			scratch.facts.set("pattern.height", bounds.size(PatternAxis.HEIGHT))
			scratch.facts.set("pattern.depth", bounds.size(PatternAxis.DEPTH))
			val dependencies = LongOpenHashSet(2)
			val dependencyPositions = LongOpenHashSet()
			val captures = Array(layout.cells.size) { index ->
				work.checkpoint()
				if (reusable != null && !affected[index]) return@Array reusable.captures[index]
				val pos = positions?.get(index) ?: cellPosition(index).also { capture(it) }
				val [block, entity] = blocks[pos.asLong()]!!
				dependencies.clear()
				dependencies.add(pos.asLong())
				if (block != null) {
					scratch.updateCached(pos, layout.predicate(index), block, entity)
					PreparedRuleCompiler.dependencies(layout.predicate(index), scratch, dependencies)
				}
				val reads = dependencies.toLongArray()
				for (dependency in reads) {
					if (dependency == pos.asLong()) continue
					if (work.sliced) {
						capture(BlockPos.of(dependency))
					} else if (!refreshed.contains(dependency)) {
						dependencyPositions.add(dependency)
					}
				}
				CapturedPatternCell(pos, block, entity, entity as? IMultiPart, reads)
			}
			val orderedDependencies = dependencyPositions.toLongArray()
			LongArrays.quickSort(orderedDependencies, READ_ORDER)
			for (packed in orderedDependencies) capture(BlockPos.of(packed), reusable != null && changed.contains(packed))
			val compiler = if (reusable != null && !hasAffectedCells) reusable.compiler else reusable?.compiler?.extend(blocks) ?: PreparedRuleCompiler(blocks)
			val cells = Array(captures.size) { index ->
				work.checkpoint()
				if (reusable != null && !affected[index]) return@Array reusable.input.cells[index]
				(val path, val repeatPath, val depth1 = depth, val height1 = height, val width1 = width, val predicate, val token, val scopes) = layout.cells[index]
				val [pos, block, entity, part] = captures[index]
				if (block != null) scratch.updateCached(pos, predicate, block, entity)
				val root = compiler.compile(predicate, scratch, block != null)
				val shareable = part == null || predicate.isAny() || !part.isFormed || part.hasController(target.controllerPos, target.structureName) || part.canShared(scratch.lastController, target.structureName)
				val directional = block == null || pattern.matchesDirectionalPredicate(predicate, scratch, front, up, flipped)
				PreparedCell(path, repeatPath, depth1, height1, width1, pos.asLong(), token, scopes.toTypedArray(), root, block != null, directional, shareable)
			}
			val requirementList = ObjectArrayList<PreparedRequirement>()
			for (declaredConstraint in definition.constraints) {
				if (declaredConstraint !is PatternConstraint.Count) continue
				val scope = when (val declared = declaredConstraint.scope) {
					is PatternConstraint.Scope.All -> "all"
					is PatternConstraint.Scope.Node -> "node:${declared.id}"
					is PatternConstraint.Scope.Repeat -> "repeat:${declared.id}"
					is PatternConstraint.Scope.Fragment -> "fragment:${declared.id}"
				}
				requirementList.add(PreparedRequirement(declaredConstraint.fact, scope, declaredConstraint.minimum, declaredConstraint.maximum, declaredConstraint.message))
			}
			val requirements = requirementList.toTypedArray()
			val scopes = Array(layout.repeats.size) { index ->
				val [path, descriptor, z, y, x] = layout.repeats[index]
				PreparedScope("repeat:${descriptor.id}@$path", -1, z, y, x, position(x, y, z).asLong(), path)
			}
			// No later layout can reuse groups from a terminal's one-shot exact check.
			val groups = if (work.sliced) null else PreparedDependencyGroups.build(cells, Array(captures.size) { captures[it].dependencies }, requirements, affected, reusable?.confirmed)
			val orientationValid = definition.orientation.accepts(front, flipped)
			val input = PreparedPatternInput(cells, compiler.counterDefinitions(), requirements, scopes, orientationValid, center.asLong(), groups)
			return PatternPreparation(pattern, layout, target, center.immutable(), front, up, flipped, save, repetitions.copyOf(), selections, captures, blocks, compiler, flags, input)
		}

		internal fun encodeIO(io: IO): Int = when (io) {
			IO.IN -> 1
			IO.OUT -> 2
			IO.NONE -> 3
			IO.BOTH -> 0
		}
		internal fun decodeIO(io: Int): IO? = when (io) {
			1 -> IO.IN
			2 -> IO.OUT
			3 -> IO.NONE
			0 -> IO.BOTH
			else -> null
		}

		private val READ_ORDER = LongComparator { left, right ->
			var order = (BlockPos.getX(left) shr 4).compareTo(BlockPos.getX(right) shr 4)
			if (order == 0) order = (BlockPos.getZ(left) shr 4).compareTo(BlockPos.getZ(right) shr 4)
			if (order == 0) order = (BlockPos.getY(left) shr 4).compareTo(BlockPos.getY(right) shr 4)
			if (order == 0) order = BlockPos.getY(left).compareTo(BlockPos.getY(right))
			if (order == 0) order = BlockPos.getZ(left).compareTo(BlockPos.getZ(right))
			if (order == 0) order = BlockPos.getX(left).compareTo(BlockPos.getX(right))
			order
		}
	}
}

internal data class CapturedPatternBlock(val block: BlockState?, val entity: BlockEntity?)
internal data class CapturedPatternCell(val position: BlockPos, val block: BlockState?, val entity: BlockEntity?, val part: IMultiPart?, val dependencies: LongArray)
