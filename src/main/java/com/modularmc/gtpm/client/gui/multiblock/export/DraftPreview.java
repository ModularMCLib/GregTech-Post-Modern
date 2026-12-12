package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.MaterialAllocation;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlanAssembly;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlanner;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;
import com.modularmc.gtpm.data.pattern.StructurePatternResolver;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Resolves an isolated pattern with the real planner, without replacing the registered machine or its caches. */
@NullMarked
record DraftPreview(PatternDefinition definition, MultiBlockPattern pattern, StructureRequest request,
                    StructurePreview preview, long generation) {

    static DraftPreview compile(StructureScan scan, PatternDefinition definition) {
        return compile(scan, definition, null);
    }

    static DraftPreview compile(StructureScan scan, PatternDefinition definition, @Nullable DraftPreview previous) {
        var key = definition.getKey();
        var pattern = StructurePatternResolver.rebuildPattern(scan.owner(), key,
                scan.owner().getPattern(key.structureName()), definition);
        var counts = new Object2IntOpenHashMap<String>();
        var choices = PatternSelections.empty();
        if (previous != null) {
            // Inserting a section renumbers repeats. An assembly also changes the paths of its host's branches.
            for (var repeat : previous.pattern.getRepeatDescriptors())
                counts.put(repeat.id(), previous.request.repetitions().getInt(repeat.index()));
            choices = PatternSelections.of(previous.request.choices());
            for (var branch : previous.pattern.getChoiceDescriptors()) {
                String value = choices.get(branch.path());
                if (value != null) choices = choices.with(branch.id(), value);
            }
        }
        var repetitions = new IntArrayList(pattern.getRepeatDescriptors().size());
        for (var repeat : pattern.getRepeatDescriptors()) {
            int count = counts.getOrDefault(repeat.id(), repeat.minimum());
            repetitions.add(Math.clamp(count, repeat.minimum(), repeat.maximum()));
        }
        var options = new StructureRequest(key.structureName(), repetitions, Object2ObjectMaps.emptyMap(),
                false, StructureOperation.BUILD, choices);
        return resolve(scan, definition, pattern, options);
    }

    DraftPreview withOptions(StructureScan scan, StructureRequest options) {
        return resolve(scan, definition, pattern, options);
    }

    PatternLayoutCell locate(StructureScan scan, StructurePreview.Cell selected) {
        var expanded = pattern.expandLayout(request.repetitions().toIntArray(), request.choices());
        for (var cell : expanded.getCells()) {
            var offset = pattern.getActualRelativeOffset(cell.width(), cell.height(), cell.depth(),
                    scan.front(), scan.up(), request.flipMode());
            if (offset.equals(selected.relativePos())) return cell;
        }
        throw new IllegalStateException("No source cell at " + selected.relativePos());
    }

    private static DraftPreview resolve(StructureScan scan, PatternDefinition definition, MultiBlockPattern pattern,
                                        StructureRequest options) {
        options = BatchPlanner.normalizeChoices(pattern, options);
        if (definition.getBody() instanceof PatternNode.Assembly) {
            var layout = pattern.expandLayout(options.repetitions().toIntArray(), options.choices());
            var positions = new LongOpenHashSet(layout.getCells().size());
            for (var cell : layout.getCells()) {
                // These are local coordinates. SectionPos packs more vertical bits than BlockPos.
                if (!positions.add(SectionPos.asLong(cell.width(), cell.height(), cell.depth())))
                    throw new IllegalArgumentException(Component.translatable("gtpm.multiblock.editor.overlap",
                            cell.width(), cell.height(), cell.depth()).getString());
            }
        }
        var context = new BatchPlanner.ResolutionContext(null, null, null, BlockPos.ZERO, scan.front(), scan.up(),
                true, true);
        var problems = new ObjectArrayList<BuildProblem>();
        var requirements = new ObjectArrayList<CandidateExpansion.ConstraintLimit>();
        var cells = CandidateExpansion.expandStructure(scan.owner(), pattern, options, context,
                new CandidateExpansion.ConstraintIds(), requirements, problems);
        var pending = new BatchPlanner.PendingStructure(options, options.repetitions(), cells, requirements, problems);
        var materials = MaterialAllocation.create(ObjectList.of(), ObjectList.of(), context, true);
        var result = StructurePlanner.resolveStructure(scan.owner(), pending, false, context, materials);
        if (!result.valid()) throw new IllegalArgumentException(result.problems().getFirst().message().getString());
        var builds = ObjectList.of(result);
        var merged = PlanAssembly.mergeCells(ObjectList.of(), builds);
        var plan = new BatchPlan(ObjectList.of(), builds, merged, ObjectList.of(),
                PlanAssembly.fingerprint(ObjectList.of(), builds, merged, materials.sourceFingerprints(),
                        Object2ObjectMaps.emptyMap()));
        return new DraftPreview(definition, pattern, options, StructurePreview.canonical(scan.owner().getId(), plan),
                StructurePatternRegistry.generation());
    }
}
