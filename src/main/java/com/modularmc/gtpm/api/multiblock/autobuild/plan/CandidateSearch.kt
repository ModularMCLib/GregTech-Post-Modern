package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ConstraintLimit
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ResolvedCandidate
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ResolvedCandidate.Companion.wildcard
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.SelectedCell
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlanner.canUpdateDirection
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlanner.matchesCandidateDomain
import com.modularmc.gtpm.api.multiblock.pattern.constraint.PropertyBindings
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation
import it.unimi.dsi.fastutil.ints.*
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongBinaryOperator
import it.unimi.dsi.fastutil.longs.LongImmutableList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.max
import kotlin.math.min

@Trans(
    key = "gtpm.multiblock.autobuild.constraint_unsatisfied",
    source = "The selected pattern constraints cannot be satisfied.",
    translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "所选样式约束无法全部满足。")]
)

internal class CandidateSearch(
    private val noHatchMode: Boolean, private val materials: MaterialAllocation,
    private val consumeMaterials: Boolean, private val canonical: Boolean, private val scope: BuildScope
) {
    private val properties = PropertyBindings()
    private val globalCounts = Reference2IntOpenHashMap<Any>()
    private val layerCounts = Int2ObjectOpenHashMap<Reference2IntOpenHashMap<Any>>()
    private val limits = Reference2ObjectOpenHashMap<Any, ConstraintLimit>()
    private val layerLimits = Int2ObjectOpenHashMap<Reference2ObjectOpenHashMap<Any, ConstraintLimit>>()
    private val visitedStates = Object2ObjectOpenHashMap<SearchState, SelectionScore>()
    private var orderedLimits: ObjectList<ConstraintLimit> = ObjectList.of()
    private var orderedLayerLimits: ObjectList<LayerLimit> = ObjectList.of()
    private var budgetKeys: ObjectList<MaterialKey> = ObjectList.of()
    private var bestScore: SelectionScore? = null
    private var bestGroupCounts: Array<IntArray>? = null

    fun solve(
        source: ObjectList<UnresolvedCell>,
        requirements: ObjectList<ConstraintLimit>,
        problems: ObjectList<BuildProblem>
    ): ObjectList<SelectedCell> {
        val excludedLimits = if (noHatchMode) ReferenceOpenHashSet<Any>() else ReferenceSets.emptySet<Any>()
        var cells = if (noHatchMode) filterHatches(source, excludedLimits) else source
        registerLimits(cells, requirements, excludedLimits)
        // Keep the limits of alternatives eliminated by the user's choices.
        if (!canonical && !noHatchMode && !scope.hatches.isEmpty()) {
            cells = HatchAssignments.apply(cells, scope.hatches, problems)
            if (cells.isEmpty()) return ObjectList.of<SelectedCell>()
        }
        val groups = groupCells(cells)
        val groupCounts = Array(groups.size) { IntArray(groups[it].representative.candidates.size) }
        val budget = SearchBudget(materials.copyRemaining(), materials.unlimited)
        search(groups, 0, budget, SelectionScore.ZERO, groupCounts)
        val selectedCounts = bestGroupCounts
        if (selectedCounts == null) {
            problems.add(
                problem(
                    null,
                    "gtpm.multiblock.autobuild.constraint_unsatisfied"
                )
            )
            return ObjectList.of<SelectedCell>()
        }
        val cellAssignments = projectAssignments(cells, groups, selectedCounts)
        val result = ObjectArrayList<SelectedCell>(cells.size)
        for (index in cells.indices) {
            val cell = cells.get(index)
            val selected = cell.candidates.get(cellAssignments[index])
            result.add(SelectedCell(cell, selected))
        }
        return ObjectImmutableList<SelectedCell>(result)
    }

    private fun projectAssignments(
        cells: ObjectList<UnresolvedCell>, groups: ObjectList<VariableGroup>,
        selectedCounts: Array<IntArray>
    ): IntArray {
        val groupByCell = IntArray(cells.size) { -1 }
        val remainingCounts: Array<IntArray> = copyCounts(selectedCounts)
        for (groupIndex in groups.indices) {
            val group = groups.get(groupIndex)
            for (i in group.cellIndices.indices) {
                val cellIndex = group.cellIndices.getInt(i)
                check(groupByCell[cellIndex] < 0) { "Constraint solver assigned one cell to multiple groups" }
                groupByCell[cellIndex] = groupIndex
            }
        }

        val budget = SearchBudget(materials.copyRemaining(), materials.unlimited)
        val assignments = IntArray(cells.size)
        for (cellIndex in cells.indices) {
            val groupIndex = groupByCell[cellIndex]
            check(groupIndex >= 0) { "Constraint solver did not assign a group for cell " + cellIndex }
            val cell = cells.get(cellIndex)
            var candidateIndex = -1
            val ordered = orderedCandidates(cell, budget)
            for (i in ordered.indices) {
                val candidate = ordered.getInt(i)
                if (remainingCounts[groupIndex][candidate] > 0) {
                    candidateIndex = candidate
                    break
                }
            }
            check(candidateIndex >= 0) {
                "Constraint solution could not be projected onto cell " +
                        cell.cellKey
            }
            applyCandidate(cell, cell.candidates.get(candidateIndex), 1, budget)
            remainingCounts[groupIndex][candidateIndex]--
            assignments[cellIndex] = candidateIndex
        }

        for (groupCounts in remainingCounts) {
            for (count in groupCounts) {
                check(count == 0) { "Constraint solution projection left unassigned candidates" }
            }
        }
        return assignments
    }

    private fun registerLimits(
        cells: ObjectList<UnresolvedCell>, requirements: ObjectList<ConstraintLimit>,
        excludedLimits: ReferenceSet<Any>
    ) {
        val encounteredKeys = ObjectLinkedOpenHashSet<MaterialKey>()
        for (cell in cells) {
            for (candidate in cell.candidates) {
                if (candidate.materialKey != null) encounteredKeys.add(candidate.materialKey)
                for (limit in candidate.limits) {
                    limits.putIfAbsent(limit.key, limit)
                    if (limit.layerMin >= 0 || limit.layerMax >= 0) {
                        layerLimits.computeIfAbsent(
                            cell.layer,
                            Int2ObjectFunction { ignored: Int -> Reference2ObjectOpenHashMap<Any, ConstraintLimit>() })
                            .putIfAbsent(limit.key, limit)
                    }
                }
            }
        }
        // Shared casing constraints remain; requirements supplied only by removed hatches do not.
        for (requirement in requirements) {
            if (!excludedLimits.contains(requirement.key) || limits.containsKey(requirement.key)) {
                limits.put(requirement.key, requirement)
            }
        }
        orderedLimits = ObjectArrayList(limits.values).also { it.sortWith(compareBy(ConstraintLimit::id)) }
        val layers = ObjectArrayList<LayerLimit>()
        for (entry in layerLimits.int2ObjectEntrySet()) {
            for (limit in entry.value.values) layers.add(LayerLimit(entry.intKey, limit))
        }
        layers.sortWith(compareBy<LayerLimit> { it.layer }.thenBy { it.limit.id })
        orderedLayerLimits = layers
        budgetKeys = ObjectImmutableList(encounteredKeys)
    }

    /** Group cells only when both their constraints and their placement cost are interchangeable. */
    private fun groupCells(cells: ObjectList<UnresolvedCell>): ObjectList<VariableGroup> {
        val grouped = Object2ObjectLinkedOpenHashMap<GroupKey, IntArrayList>()
        for (index in cells.indices) {
            val cell = cells[index]
            val candidates = cell.candidates.mapTo(ObjectArrayList()) { candidate ->
                val ids = candidate.limits.mapTo(ObjectArrayList()) { it.id }
                ids.sort()
                CandidateKey(
                    candidate.state, candidate.materialKey, candidate.blockInfo.hasBlockEntity(), candidate.hatch,
                    candidate.any, candidate.order, candidate.tierGroups, ids, candidate.observation.properties
                )
            }
            val layer = if (layerLimits.containsKey(cell.layer)) cell.layer else -1
            val key = GroupKey(layer, cell.observedState, cell.requiredDirection, cell.relativePos == BlockPos.ZERO, scope.includes(cell.relativePos), candidates)
            grouped.getOrPut(key) { IntArrayList() }.add(index)
        }
        val groups = grouped.values.mapTo(ObjectArrayList()) { VariableGroup(it, cells[it.getInt(0)]) }
        groups.sortWith(compareBy<VariableGroup> { !it.hasConstraints() }.thenBy { it.representative.candidates.size }
            .thenByDescending { it.constraintCount() }.thenBy { it.cellIndices.getInt(0) })
        return groups
    }

    private fun search(
        groups: ObjectList<VariableGroup>, groupIndex: Int, budget: SearchBudget,
        score: SelectionScore, groupCounts: Array<IntArray>
    ): Boolean {
        if (!canStillSatisfy(groups, groupIndex) || !canBeatBest(groups, groupIndex, budget, score)) {
            return false
        }
        if (groupIndex == groups.size) {
            if (!minimumsSatisfied()) return false
            val best = bestScore
            if (best == null || score < best) {
                bestScore = score
                bestGroupCounts = copyCounts(groupCounts)
            }
            return true
        }
        val stateKey = stateKey(groupIndex, -1, 0, budget)
        val previous = visitedStates[stateKey]
        if (previous != null && previous.compareTo(score) <= 0) return false
        visitedStates.put(stateKey, score)

        val group = groups.get(groupIndex)
        if (!group.hasConstraints()) {
            return searchGreedyGroup(groups, groupIndex, budget, score, groupCounts)
        }
        val candidates = orderedCandidates(group.representative, budget)
        return enumerateGroup(
            groups, groupIndex, budget, score, groupCounts, candidates, 0,
            group.cellIndices.size
        )
    }

    private fun searchGreedyGroup(
        groups: ObjectList<VariableGroup>, groupIndex: Int, budget: SearchBudget,
        score: SelectionScore, groupCounts: Array<IntArray>
    ): Boolean {
        val group = groups.get(groupIndex)
        val cell = group.representative
        val applied: ObjectArrayList<AppliedCandidate> = ObjectArrayList<AppliedCandidate>(group.cellIndices.size)
        var nextScore = score
        for (ignored in group.cellIndices.indices) {
            val ordered = orderedCandidates(cell, budget)
            if (ordered.isEmpty()) {
                undoApplied(cell, applied, budget, groupCounts[groupIndex])
                return false
            }
            val candidateIndex = ordered.getInt(0)
            val choice = applyCandidate(cell, cell.candidates.get(candidateIndex), 1, budget)
            groupCounts[groupIndex][candidateIndex]++
            applied.add(choice)
            nextScore = nextScore.add(choice.score)
        }
        val found = search(groups, groupIndex + 1, budget, nextScore, groupCounts)
        undoApplied(cell, applied, budget, groupCounts[groupIndex])
        return found
    }

    private fun enumerateGroup(
        groups: ObjectList<VariableGroup>, groupIndex: Int, budget: SearchBudget,
        score: SelectionScore, groupCounts: Array<IntArray>, candidateOrder: IntList,
        candidateCursor: Int, remainingCells: Int
    ): Boolean {
        if (remainingCells == 0) {
            return search(groups, groupIndex + 1, budget, score, groupCounts)
        }
        if (candidateCursor == candidateOrder.size) {
            return false
        }
        val cell = groups.get(groupIndex).representative
        if (availableCells(cell, candidateOrder, candidateCursor, remainingCells, null) < remainingCells) return false
        for (limit in orderedLimits) {
            val needed = limit.min - globalCounts.getInt(limit.key)
            if (needed > 0 && availableCells(cell, candidateOrder, candidateCursor, remainingCells, limit.key) +
                remainingContributors(groups, groupIndex + 1, limit.key, null) < needed
            ) return false
        }
        for (layerLimit in orderedLayerLimits) {
            val limit = layerLimit.limit
            val needed = limit.layerMin - layerCount(layerLimit.layer, limit.key)
            if (needed <= 0) continue
            val available = if (layerLimit.layer == cell.layer) availableCells(
                cell,
                candidateOrder,
                candidateCursor,
                remainingCells,
                limit.key
            ) else 0
            if (available + remainingContributors(
                    groups,
                    groupIndex + 1,
                    limit.key,
                    layerLimit.layer
                ) < needed
            ) return false
        }
        if (bestScore != null) {
            var minimum: SelectionScore? = null
            for (cursor in candidateCursor..<candidateOrder.size) {
                val candidate = cell.candidates.get(candidateOrder.getInt(cursor))
                if (!withinMaximums(cell.layer, candidate) ||
                    !properties.accepts(candidate.observation.properties)
                ) continue
                val cost = optimisticCandidateScore(cell, candidate, budget)
                if (minimum == null || cost.compareTo(minimum) < 0) minimum = cost
            }
            if (minimum == null || !canBeatBest(
                    groups, groupIndex + 1, budget,
                    score.add(minimum.times(remainingCells))
                )
            ) return false
        }
        val stateKey = stateKey(groupIndex, candidateCursor, remainingCells, budget)
        val previous = visitedStates[stateKey]
        if (previous != null && previous.compareTo(score) <= 0) return false
        visitedStates.put(stateKey, score)

        val candidateIndex = candidateOrder.getInt(candidateCursor)
        val candidate = cell.candidates.get(candidateIndex)
        val maximum = if (properties.accepts(candidate.observation.properties)) candidateCapacity(
            cell.layer,
            candidate,
            remainingCells
        ) else 0
        val minimum = if (candidateCursor + 1 == candidateOrder.size) remainingCells else 0
        var found = false
        for (count in maximum downTo minimum) {
            val applied = applyCandidate(cell, candidate, count, budget)
            groupCounts[groupIndex][candidateIndex] = count
            if (enumerateGroup(
                    groups, groupIndex, budget, score.add(applied.score), groupCounts,
                    candidateOrder, candidateCursor + 1, remainingCells - count
                )
            ) {
                found = true
            }
            groupCounts[groupIndex][candidateIndex] = 0
            undoCandidate(cell, applied, budget)
        }
        return found
    }

    private fun availableCells(cell: UnresolvedCell, order: IntList, start: Int, count: Int, key: Any?): Int {
        var available = 0
        for (i in start until order.size) {
            val candidate = cell.candidates[order.getInt(i)]
            if (!properties.accepts(candidate.observation.properties) || key != null && candidate.limits.none { it.key === key }) continue
            available += candidateCapacity(cell.layer, candidate, count - available)
            if (available == count) break
        }
        return available
    }

    private fun orderedCandidates(cell: UnresolvedCell, budget: SearchBudget): IntList {
        var candidates: IntList = IntArrayList()
        for (index in cell.candidates.indices) {
            val candidate = cell.candidates.get(index)
            if (withinMaximums(cell.layer, candidate) &&
                properties.accepts(candidate.observation.properties)
            ) {
                candidates.add(index)
            }
        }
        if (budget.unlimited) {
            // Equivalent effects with unlimited materials are dominated by the earliest declared candidate.
            val representatives: Object2IntLinkedOpenHashMap<CandidateEffect> =
                Object2IntLinkedOpenHashMap<CandidateEffect>()
            representatives.defaultReturnValue(-1)
            for (i in candidates.indices) {
                val index = candidates.getInt(i)
                val candidate = cell.candidates[index]
                val effect = CandidateEffect(
                    candidate.limits, candidate.observation.properties,
                    modificationCost(cell, candidate), candidate.any
                )
                val previous = representatives.getInt(effect)
                if (previous < 0 || candidate.order < cell.candidates.get(previous).order) {
                    representatives.put(effect, index)
                }
            }
            candidates = IntArrayList(representatives.values)
        }
        candidates.sort(IntComparator { left: Int, right: Int ->
            val first = cell.candidates.get(left)
            val second = cell.candidates.get(right)
            var order = Integer.compare(requiredPriority(cell, first), requiredPriority(cell, second))
            if (order != 0) return@IntComparator order
            order = exactObserved(cell, second).compareTo(exactObserved(cell, first))
            if (order != 0) return@IntComparator order
            order = Integer.compare(
                if (willPlace(cell, first)) budget.rank(first.materialKey) else 0,
                if (willPlace(cell, second)) budget.rank(second.materialKey) else 0
            )
            if (order != 0) return@IntComparator order
            order = Integer.compare(
                if (canonical) previewPriority(first) else 0,
                if (canonical) previewPriority(second) else 0
            )
            if (order != 0) return@IntComparator order
            order = Integer.compare(first.order, second.order)
            if (order != 0) order else BuiltInRegistries.BLOCK.getKey(first.state.getBlock()).toString()
                .compareTo(BuiltInRegistries.BLOCK.getKey(second.state.getBlock()).toString())
        })
        return candidates
    }

    private fun applyCandidate(
        cell: UnresolvedCell, candidate: ResolvedCandidate,
        count: Int, budget: SearchBudget
    ): AppliedCandidate {
        if (count == 0) {
            return AppliedCandidate(candidate, 0, BudgetUse.EMPTY, SelectionScore.ZERO)
        }
        val previewPenalty = previewPenalty(candidate, count)
        increment(cell.layer, candidate, count)
        properties.add(candidate.observation.properties, count)
        val budgetUse =
            if (willPlace(cell, candidate)) budget.consume(candidate.materialKey, count) else BudgetUse.EMPTY
        val score = SelectionScore(
            SelectionScore.saturatedMultiply(modificationCost(cell, candidate), count),
            budgetUse.sourceCost, previewPenalty,
            SelectionScore.saturatedMultiply(candidate.order.toLong(), count)
        )
        return AppliedCandidate(candidate, count, budgetUse, score)
    }

    private fun undoCandidate(cell: UnresolvedCell, applied: AppliedCandidate, budget: SearchBudget) {
        if (applied.count == 0) return
        budget.restore(applied.candidate.materialKey, applied.budgetUse)
        increment(cell.layer, applied.candidate, -applied.count)
        properties.add(applied.candidate.observation.properties, -applied.count)
    }

    private fun undoApplied(
        cell: UnresolvedCell, applied: ObjectList<AppliedCandidate>, budget: SearchBudget,
        counts: IntArray
    ) {
        for (index in applied.indices.reversed()) {
            val candidate = applied.get(index)
            val candidateIndex = cell.candidates.indexOf(candidate.candidate)
            counts[candidateIndex]--
            undoCandidate(cell, candidate, budget)
        }
    }

    private fun previewPenalty(candidate: ResolvedCandidate, count: Int): Long {
        if (!canonical) return 0
        var desired = 0
        for (limit in candidate.limits) {
            if (limit.previewCount > 0) desired = max(desired, limit.previewCount - globalCounts.getInt(limit.key))
        }
        return max(0, count - desired).toLong()
    }

    private fun canBeatBest(
        groups: ObjectList<VariableGroup>, groupIndex: Int, budget: SearchBudget,
        score: SelectionScore
    ): Boolean {
        val best = bestScore ?: return true
        var optimistic = score
        for (index in groupIndex..<groups.size) {
            val group = groups.get(index)
            val cell = group.representative
            var minimum: SelectionScore? = null
            for (candidate in cell.candidates) {
                if (!withinMaximums(cell.layer, candidate)) continue
                val candidateCost = optimisticCandidateScore(cell, candidate, budget)
                if (minimum == null || candidateCost.compareTo(minimum) < 0) minimum = candidateCost
            }
            if (minimum == null) return false
            optimistic = optimistic.add(minimum.times(group.cellIndices.size))
        }
        return optimistic < best
    }

    private fun optimisticCandidateScore(
        cell: UnresolvedCell, candidate: ResolvedCandidate,
        budget: SearchBudget
    ): SelectionScore {
        val sourceCost =
            (if (willPlace(cell, candidate) && !budget.unlimited) budget.rank(candidate.materialKey) else 0).toLong()
        return SelectionScore(
            modificationCost(cell, candidate), sourceCost,
            (if (canonical) previewPriority(candidate) else 0).toLong(), candidate.order.toLong()
        )
    }

    private fun modificationCost(cell: UnresolvedCell, candidate: ResolvedCandidate): Long {
        if (!consumeMaterials || candidate.any || exactObserved(cell, candidate) ||
            cell.relativePos == BlockPos.ZERO
        ) {
            return 0
        }
        if (candidate.state.isAir()) {
            return (if (cell.observedState == null || cell.observedState.isAir()) 0 else 1).toLong()
        }
        return 1
    }

    private fun requiredPriority(cell: UnresolvedCell, candidate: ResolvedCandidate): Int {
        var contributes = false
        for (limit in candidate.limits) {
            if (limit.min >= 0 && globalCounts.getInt(limit.key) < limit.min ||
                limit.layerMin >= 0 && layerCount(cell.layer, limit.key) < limit.layerMin
            ) {
                contributes = true
            }
        }
        return if (contributes) 0 else 1
    }

    private fun previewPriority(candidate: ResolvedCandidate): Int {
        for (limit in candidate.limits) {
            if (limit.previewCount >= 0 && globalCounts.getInt(limit.key) < limit.previewCount) return 0
        }
        return 1
    }

    private fun exactObserved(cell: UnresolvedCell, candidate: ResolvedCandidate): Boolean {
        return cell.observedState != null && matchesCandidateDomain(cell, candidate, cell.observedState)
    }

    private fun willPlace(cell: UnresolvedCell, candidate: ResolvedCandidate): Boolean {
        return consumeMaterials && candidate.materialKey != null && !candidate.state.isAir() && (cell.relativePos != BlockPos.ZERO) && !exactObserved(
            cell,
            candidate
        ) && !canUpdateDirection(cell, candidate) && (cell.observedState == null ||
                scope.restrict(
                    cell.relativePos, cell.observedState, candidate.state,
                    CellAction.PLACE
                ) == CellAction.PLACE)
    }

    private fun withinMaximums(layer: Int, candidate: ResolvedCandidate): Boolean {
        for (limit in candidate.limits) {
            if (limit.max >= 0 && globalCounts.getInt(limit.key).toLong() + 1 > limit.max) return false
            if (limit.layerMax >= 0 &&
                layerCount(layer, limit.key).toLong() + 1 > limit.layerMax
            ) return false
        }
        return true
    }

    private fun increment(layer: Int, candidate: ResolvedCandidate, amount: Int) {
        if (candidate.limits.isEmpty()) return
        val counts = layerCounts.computeIfAbsent(layer, Int2ObjectFunction { Reference2IntOpenHashMap() })
        for (limit in candidate.limits) {
            globalCounts.addTo(limit.key, amount)
            counts.addTo(limit.key, amount)
        }
    }

    private fun minimumsSatisfied(): Boolean {
        for (limit in limits.values) {
            if (limit.min >= 0 && globalCounts.getInt(limit.key) < limit.min) {
                return false
            }
        }
        for (layerEntry in layerLimits.int2ObjectEntrySet()) {
            for (limit in layerEntry.value.values) {
                if (limit.layerMin >= 0 && layerCount(layerEntry.getIntKey(), limit.key) < limit.layerMin) {
                    return false
                }
            }
        }
        return true
    }

    private fun canStillSatisfy(groups: ObjectList<VariableGroup>, groupIndex: Int): Boolean {
        for (index in groupIndex..<groups.size) {
            val group = groups.get(index)
            val cell = group.representative
            var capacity: Long = 0
            for (candidate in cell.candidates) {
                capacity += candidateCapacity(cell.layer, candidate, group.cellIndices.size).toLong()
                if (capacity >= group.cellIndices.size) break
            }
            if (capacity < group.cellIndices.size) {
                return false
            }
        }
        for (limit in limits.values) {
            if (limit.max >= 0 && globalCounts.getInt(limit.key) > limit.max) return false
            if (limit.min >= 0 && globalCounts.getInt(limit.key) +
                remainingContributors(groups, groupIndex, limit.key, null) < limit.min
            ) {
                return false
            }
        }
        for (layerEntry in layerLimits.int2ObjectEntrySet()) {
            val layer = layerEntry.getIntKey()
            for (limit in layerEntry.value.values) {
                if (limit.layerMax >= 0 && layerCount(layer, limit.key) > limit.layerMax) return false
                if (limit.layerMin >= 0 && layerCount(layer, limit.key) +
                    remainingContributors(groups, groupIndex, limit.key, layer) < limit.layerMin
                ) {
                    return false
                }
            }
        }
        return true
    }

    private fun candidateCapacity(layer: Int, candidate: ResolvedCandidate, maximum: Int): Int {
        var capacity = maximum
        for (limit in candidate.limits) {
            if (limit.max >= 0) {
                capacity = min(capacity, limit.max - globalCounts.getInt(limit.key))
            }
            if (limit.layerMax >= 0) {
                capacity = min(capacity, limit.layerMax - layerCount(layer, limit.key))
            }
        }
        return max(0, capacity)
    }

    private fun remainingContributors(groups: ObjectList<VariableGroup>, start: Int, key: Any, layer: Int?): Int {
        var remaining = 0
        for (index in start until groups.size) {
            val group = groups[index]
            val cell = group.representative
            if (layer != null && cell.layer != layer) continue
            if (cell.candidates.any { candidate -> withinMaximums(cell.layer, candidate) && candidate.limits.any { it.key === key } }) {
                remaining = Math.addExact(remaining, group.cellIndices.size)
            }
        }
        return remaining
    }

    private fun layerCount(layer: Int, key: Any): Int = layerCounts[layer]?.getInt(key) ?: 0

    private fun stateKey(group: Int, cursor: Int, count: Int, budget: SearchBudget): SearchState {
        val global = IntArray(orderedLimits.size) { i ->
            val limit = orderedLimits[i]
            val actual = globalCounts.getInt(limit.key)
            if (limit.max >= 0) actual else min(actual, maxOf(0, limit.min, limit.previewCount))
        }
        val layers = IntArray(orderedLayerLimits.size) { i ->
            val entry = orderedLayerLimits[i]
            val actual = layerCount(entry.layer, entry.limit.key)
            if (entry.limit.layerMax >= 0) actual else entry.limit.layerMin.coerceIn(0, actual)
        }
        return SearchState(group, cursor, count, IntImmutableList(global), IntImmutableList(layers), budget.values(budgetKeys), properties.values())
    }

    private fun copyCounts(source: Array<IntArray>) = Array(source.size) { source[it].clone() }

    private fun filterHatches(cells: ObjectList<UnresolvedCell>, excluded: ReferenceSet<Any>): ObjectList<UnresolvedCell> =
        cells.mapTo(ObjectArrayList(cells.size)) { cell ->
            val candidates = ObjectArrayList<ResolvedCandidate>()
            var installed: ResolvedCandidate? = null
            for (candidate in cell.candidates) {
                if (candidate.hatch) {
                    for (limit in candidate.limits) excluded.add(limit.key)
                    if (exactObserved(cell, candidate)) installed = candidate
                } else candidates.add(candidate)
            }
            // An installed port must never be replaced by a casing when skipping hatches.
            if (installed != null) cell.withCandidates(ObjectList.of(installed.copy(limits = ObjectList.of(), materialKey = null)))
            else {
                if (candidates.isEmpty()) candidates.add(wildcard())
                cell.withCandidates(candidates)
            }
        }

    @JvmRecord
    private data class CandidateEffect(
        val limits: ObjectList<ConstraintLimit>, val properties: Object2ObjectMap<String, Any>,
        val modifications: Long, val any: Boolean
    )

    @JvmRecord
    private data class CandidateKey(
        val state: BlockState, val materialKey: MaterialKey?,
        val hasBlockEntity: Boolean, val hatch: Boolean, val any: Boolean, val order: Int,
        val tierGroups: ObjectList<String>, val constraintIds: ObjectList<String>,
        val properties: Object2ObjectMap<String, Any>
    )

    @JvmRecord
    private data class GroupKey(
        val layer: Int, val observedState: BlockState?,
        val requiredDirection: Direction?, val controller: Boolean, val included: Boolean,
        val candidates: ObjectList<CandidateKey>
    )

    @JvmRecord
    private data class VariableGroup(val cellIndices: IntList, val representative: UnresolvedCell) {
        fun hasConstraints() = representative.candidates.any { it.limits.isNotEmpty() || it.observation.properties.isNotEmpty() }
        fun constraintCount() = representative.candidates.maxOfOrNull { it.limits.size } ?: 0
    }

    @JvmRecord
    private data class LayerLimit(val layer: Int, val limit: ConstraintLimit)

    @JvmRecord
    private data class SearchState(
        val groupIndex: Int, val candidateCursor: Int, val remainingCells: Int,
        val globalCounts: IntList, val layerCounts: IntList,
        val materialRemaining: LongList, val properties: Object2ObjectMap<String, Any>
    )

    @JvmRecord
    private data class BudgetUse(val consumedBySource: LongList, val sourceCost: Long) {
        companion object {
            val EMPTY = BudgetUse(LongList.of(), 0)
        }
    }

    @JvmRecord
    private data class AppliedCandidate(
        val candidate: ResolvedCandidate, val count: Int, val budgetUse: BudgetUse,
        val score: SelectionScore
    )

    @JvmRecord
    private data class SelectionScore(
        val modifications: Long, val sourcePriority: Long,
        val previewPenalty: Long, val declarationOrder: Long
    ) : Comparable<SelectionScore> {
        fun add(other: SelectionScore): SelectionScore {
            return SelectionScore(
                saturatedAdd(modifications, other.modifications),
                saturatedAdd(sourcePriority, other.sourcePriority),
                saturatedAdd(previewPenalty, other.previewPenalty),
                saturatedAdd(declarationOrder, other.declarationOrder)
            )
        }

        fun times(count: Int): SelectionScore {
            return SelectionScore(
                saturatedMultiply(modifications, count), saturatedMultiply(sourcePriority, count),
                saturatedMultiply(previewPenalty, count), saturatedMultiply(declarationOrder, count)
            )
        }

        override fun compareTo(other: SelectionScore): Int {
            var comparison = modifications.compareTo(other.modifications)
            if (comparison != 0) return comparison
            comparison = sourcePriority.compareTo(other.sourcePriority)
            if (comparison != 0) return comparison
            comparison = previewPenalty.compareTo(other.previewPenalty)
            return if (comparison != 0) comparison else declarationOrder.compareTo(other.declarationOrder)
        }

        companion object {
            val ZERO = SelectionScore(0, 0, 0, 0)

            private fun saturatedAdd(first: Long, second: Long): Long {
                return if (first > Long.MAX_VALUE - second) Long.MAX_VALUE else first + second
            }

            fun saturatedMultiply(value: Long, count: Int): Long {
                if (value == 0L || count == 0) return 0
                return if (value > Long.MAX_VALUE / count) Long.MAX_VALUE else value * count
            }
        }
    }

    @JvmRecord
    private data class SearchBudget(
        val remaining: ObjectList<Object2LongMap<MaterialKey>>,
        val unlimited: Boolean
    ) {
        fun rank(key: MaterialKey?): Int {
            if (key == null || unlimited) return 0
            for (index in remaining.indices) {
                if (remaining.get(index).getLong(key) > 0) return index
            }
            return missingRank()
        }

        fun missingRank(): Int {
            return remaining.size + 1
        }

        fun consume(key: MaterialKey?, count: Int): BudgetUse {
            if (key == null || unlimited || count == 0) return BudgetUse.EMPTY
            var remainingCount = count.toLong()
            var sourceCost: Long = 0
            val consumed: LongList = LongArrayList(remaining.size)
            for (index in remaining.indices) {
                val source = remaining.get(index)
                val available = source.getLong(key)
                val taken = min(available, remainingCount)
                consumed.add(taken)
                if (taken == 0L) continue
                source.put(key, available - taken)
                remainingCount -= taken
                sourceCost = Math.addExact(sourceCost, Math.multiplyExact(index.toLong(), taken))
            }
            if (remainingCount > 0) {
                sourceCost = Math.addExact(sourceCost, Math.multiplyExact(missingRank().toLong(), remainingCount))
            }
            return BudgetUse(LongImmutableList(consumed), sourceCost)
        }

        fun restore(key: MaterialKey?, use: BudgetUse) {
            if (key == null || unlimited) return
            for (index in use.consumedBySource.indices) {
                val amount = use.consumedBySource.getLong(index)
                if (amount > 0) remaining.get(index)
                    .mergeLong(key, amount, LongBinaryOperator { x: Long, y: Long -> Math.addExact(x, y) })
            }
        }

        fun values(keys: ObjectList<MaterialKey>): LongList {
            val values: LongList = LongArrayList(remaining.size * keys.size)
            for (source in remaining) {
                for (key in keys) {
                    values.add(source.getLong(key))
                }
            }
            return LongImmutableList(values)
        }
    }
}
