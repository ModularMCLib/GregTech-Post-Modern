package com.modularmc.gtpm.api.multiblock.autobuild.plan;

import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem;
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

import static com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.*;
import static com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.*;

public final class StructurePlanner {

    public static StructurePlan resolveStructure(MultiblockMachineDefinition definition,
                                                 PendingStructure pending,
                                                 boolean noHatchMode, BuildScope scope,
                                                 ResolutionContext context,
                                                 MaterialAllocation materials) {
        ObjectArrayList<BuildProblem> problems = new ObjectArrayList<>(pending.problems());
        // World access failures block execution without discarding the requested preview geometry.
        if (problems.stream().anyMatch(BuildProblem::preventsPreview)) {
            return new StructurePlan(pending.options().structureName(), pending.options().mode(),
                    pending.repetitions(), pending.options().flipMode(), ObjectList.of(), Object2LongMaps.emptyMap(),
                    problems);
        }
        boolean buildMode = pending.options().mode() == StructureOperation.BUILD;
        ObjectList<UnresolvedCell> observedCells = materials.applyVirtualWorld(pending.cells());
        if (!buildMode && !context.canonical()) {
            var plan = demolition(pending, observedCells, scope, context, problems);
            materials.applyPlan(plan);
            return plan;
        }
        if (!context.canonical()) observedCells = retainMatchingStates(pending, context, observedCells);
        CandidateSearch solver = new CandidateSearch(
                noHatchMode && buildMode, materials, buildMode, context.canonical());
        int worldProblems = problems.size();
        ObjectList<SelectedCell> selected = solver.solve(observedCells, pending.requirements(), problems);
        if (problems.size() != worldProblems) {
            return new StructurePlan(pending.options().structureName(), pending.options().mode(),
                    pending.repetitions(), pending.options().flipMode(), ObjectList.of(), Object2LongMaps.emptyMap(),
                    problems);
        }

        ObjectArrayList<PlannedCell> planned = new ObjectArrayList<>(selected.size());
        Object2LongMap<MaterialKey> materialCounts = new Object2LongLinkedOpenHashMap<>();
        for (int index = 0; index < selected.size(); index++) {
            SelectedCell selectedCell = selected.get(index);
            UnresolvedCell cell = selectedCell.cell();
            ResolvedCandidate candidate = selectedCell.candidate();
            BlockState observed = cell.observedState();
            CellAction action = resolveAction(definition, pending.options().mode(), cell, candidate,
                    observed);
            BlockState targetState = candidate.state();
            if (observed != null && (buildMode || action == CellAction.CONTROLLER)) {
                action = scope.restrict(cell.relativePos(), observed, targetState, action);
                if (action == CellAction.KEEP || action == CellAction.CONTROLLER) {
                    targetState = observed;
                } else if (action == CellAction.UPDATE_DIRECTION && cell.requiredDirection() != null) {
                    targetState = MultiBlockPattern.applyDirectionalState(observed, cell.requiredDirection());
                }
            }
            ObjectList<MaterialKey> candidateKeys = cell.candidates().stream().map(ResolvedCandidate::materialKey)
                    .filter(Objects::nonNull).distinct().collect(ObjectImmutableList.toList());
            ObjectList<BlockState> stateCandidates = cell.candidates().stream()
                    .filter(candidateState -> !candidateState.any())
                    .map(ResolvedCandidate::state).distinct().collect(ObjectImmutableList.toList());
            MaterialKey materialKey = candidate.materialKey();
            if (action == CellAction.PLACE && materialKey != null) {
                materialCounts.mergeLong(materialKey, 1L, Math::addExact);
            }
            planned.add(new PlannedCell(cell.structureName(), cell.cellKey(), cell.relativePos(), cell.worldPos(),
                    targetState, observed, candidate.blockInfo().withState(targetState), action, cell.predicate(),
                    stateCandidates,
                    cell.requiredDirection(), candidateKeys, materialKey, candidate.tierGroups(),
                    candidate.limits().stream().map(ConstraintLimit::id).collect(ObjectImmutableList.toList()),
                    observedCells.get(index).candidates().stream().anyMatch(ResolvedCandidate::hatch)));
        }
        PlannedCell missingCell = buildMode && worldProblems == 0 ? materials.commitStructure(planned) : null;
        if (missingCell != null) {
            problems.add(problem(missingCell.worldPos(),
                    "gtpm.multiblock.autobuild.missing_material", position(missingCell.worldPos())));
        }
        StructurePlan result = new StructurePlan(pending.options().structureName(),
                pending.options().mode(),
                pending.repetitions(), pending.options().flipMode(), planned, materialCounts, problems);
        materials.applyPlan(result);
        return result;
    }

    /** Keep the installed state's unbound properties (e.g. a bus facing) when the original rule accepts them. */
    private static ObjectList<UnresolvedCell> retainMatchingStates(PendingStructure pending, ResolutionContext context,
                                                                   ObjectList<UnresolvedCell> cells) {
        var options = pending.options();
        ObjectList<UnresolvedCell> result = cells;
        try (var matcher = new StructureCellMatcher(context.controller(), options.structureName(),
                options.flipMode())) {
            for (int i = 0; i < cells.size(); i++) {
                var cell = cells.get(i);
                var observed = cell.observedState();
                if (observed == null || observed.isAir() || cell.relativePos().equals(BlockPos.ZERO)) continue;
                int match = -1;
                for (int j = 0; j < cell.candidates().size(); j++) {
                    var candidate = cell.candidates().get(j);
                    if (observed.equals(candidate.state())) {
                        match = -1;
                        break;
                    }
                    if (match < 0 && observed.is(candidate.state().getBlock())) match = j;
                }
                if (match < 0 || !matcher.matches(cell.worldPos(), cell.predicate())) continue;
                // Preserve the candidate's solver constraints and tier domain. Only its concrete state changes.
                var candidates = new ObjectArrayList<>(cell.candidates());
                var candidate = candidates.get(match);
                candidates.set(match, new ResolvedCandidate(observed, candidate.blockInfo().withState(observed),
                        candidate.limits(), candidate.hatch(), candidate.tierGroups(), candidate.order(),
                        candidate.materialKey(), false, candidate.observation()));
                if (result == cells) result = new ObjectArrayList<>(cells);
                result.set(i, cell.withCandidates(candidates));
            }
        }
        return result;
    }

    private static StructurePlan demolition(PendingStructure pending, ObjectList<UnresolvedCell> observedCells,
                                            BuildScope scope, ResolutionContext context, ObjectList<BuildProblem> problems) {
        var options = pending.options();
        var planned = new ObjectArrayList<PlannedCell>(observedCells.size());
        // Use the original cell rule even when the player chose a different tier or disabled hatch placement.
        try (var matcher = new StructureCellMatcher(context.controller(), options.structureName(),
                options.flipMode())) {
            for (var cell : observedCells) {
                var observed = cell.observedState();
                if (observed == null || observed.isAir()) continue;
                var action = CellAction.CONTROLLER;
                if (!cell.relativePos().equals(BlockPos.ZERO)) {
                    if (!matcher.matches(cell.worldPos(), cell.predicate())) continue;
                    action = scope.restrict(cell.relativePos(), observed, observed, CellAction.DEMOLISH_CANDIDATE);
                }
                planned.add(new PlannedCell(cell.structureName(), cell.cellKey(), cell.relativePos(), cell.worldPos(),
                        observed, observed, PlannedBlockInfo.from(observed), action, cell.predicate(),
                        ObjectList.of(observed), cell.requiredDirection(), ObjectList.of(), null, ObjectList.of(),
                        ObjectList.of(), observed.hasBlockEntity() && isHatch(observed.getBlock())));
            }
        }
        return new StructurePlan(options.structureName(), options.mode(), pending.repetitions(), options.flipMode(),
                planned, Object2LongMaps.emptyMap(), problems);
    }

    private static CellAction resolveAction(MultiblockMachineDefinition definition, StructureOperation mode,
                                            UnresolvedCell cell, ResolvedCandidate candidate,
                                            @Nullable BlockState observed) {
        if (candidate.any()) return CellAction.IGNORE_ANY;
        boolean controllerCell = cell.relativePos().equals(BlockPos.ZERO) &&
                candidate.state().is(definition.getBlock());
        if (controllerCell) return CellAction.CONTROLLER;
        if (mode == StructureOperation.DEMOLISH)
            return candidate.state().isAir() ? CellAction.KEEP : CellAction.DEMOLISH_CANDIDATE;
        if (candidate.state().isAir()) {
            return observed == null || observed.isAir() ? CellAction.KEEP :
                    CellAction.CLEAR_FOR_AIR;
        }
        if (observed != null) {
            if (matchesCandidateDomain(cell, candidate, observed)) return CellAction.KEEP;
            if (canUpdateDirection(cell, candidate)) {
                return CellAction.UPDATE_DIRECTION;
            }
        }
        return CellAction.PLACE;
    }

    public static boolean matchesCandidateDomain(UnresolvedCell cell, ResolvedCandidate candidate,
                                                 BlockState observed) {
        return observed.equals(candidate.state()) &&
                (cell.requiredDirection() == null ||
                        MultiBlockPattern.matchesDirectionalState(observed, cell.requiredDirection()));
    }

    public static boolean canUpdateDirection(UnresolvedCell cell, ResolvedCandidate candidate) {
        BlockState observed = cell.observedState();
        Direction requiredDirection = cell.requiredDirection();
        if (observed == null || requiredDirection == null || !observed.is(candidate.state().getBlock())) {
            return false;
        }
        BlockState corrected = MultiBlockPattern.applyDirectionalState(observed, requiredDirection);
        return !observed.equals(corrected) && corrected.equals(candidate.state());
    }
}
