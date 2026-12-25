package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.MaterialAllocation;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlanAssembly;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlanner;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.client.gui.multiblock.selection.TemplateLinks;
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
                    StructurePreview preview, PatternLayout expanded, TemplateLinks links, long generation) {

    static DraftPreview compile(StructureScan scan, PatternDefinition definition) {
        return compile(scan, definition, null);
    }

    private static MultiBlockPattern rebuild(StructureScan scan, PatternDefinition definition) {
        var key = definition.getKey();
        return StructurePatternResolver.rebuildPattern(scan.owner(), key, scan.owner().getPattern(key.structureName()),
                definition);
    }

    static DraftPreview restore(StructureScan scan, RecentScanDraft saved) {
        return resolve(scan, saved.definition(), rebuild(scan, saved.definition()), saved.request());
    }

    static DraftPreview compile(StructureScan scan, PatternDefinition definition, @Nullable DraftPreview previous) {
        var pattern = rebuild(scan, definition);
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
        var options = new StructureRequest(definition.getKey().structureName(), repetitions,
                Object2ObjectMaps.emptyMap(),
                false, StructureOperation.BUILD, choices);
        return resolve(scan, definition, pattern, options);
    }

    DraftPreview withOptions(StructureScan scan, StructureRequest options) {
        return resolve(scan, definition, pattern, options);
    }

    /** Resolve every hit in one pass over the packed layout. Keep the primary selection first. */
    ObjectList<PatternLayoutCell> locate(StructureScan scan, ObjectList<StructurePreview.Cell> selected) {
        if (selected.isEmpty()) return ObjectList.of();
        var width = pattern.getActualRelativeOffset(1, 0, 0, scan.front(), scan.up(), request.flipMode());
        var height = pattern.getActualRelativeOffset(0, 1, 0, scan.front(), scan.up(), request.flipMode());
        var depth = pattern.getActualRelativeOffset(0, 0, 1, scan.front(), scan.up(), request.flipMode());
        var hits = new LongOpenHashSet(selected.size());
        long primary = 0;
        for (int i = 0; i < selected.size(); i++) {
            var local = StructureScan.project(selected.get(i).relativePos(), width, height, depth);
            long key = SectionPos.asLong(local.getX(), local.getY(), local.getZ());
            if (i == 0) primary = key;
            hits.add(key);
        }
        var result = new ObjectArrayList<PatternLayoutCell>(hits.size());
        for (int i = 0; i < expanded.getCells().size() && !hits.isEmpty(); i++) {
            long key = SectionPos.asLong(expanded.width(i), expanded.height(i), expanded.depth(i));
            if (!hits.remove(key)) continue;
            var cell = expanded.getCells().get(i);
            if (key == primary) result.addFirst(cell);
            else result.add(cell);
        }
        if (!hits.isEmpty())
            throw new IllegalArgumentException(Component.translatable("gtpm.multiblock.editor.stale").getString());
        return result;
    }

    private static DraftPreview resolve(StructureScan scan, PatternDefinition definition, MultiBlockPattern pattern,
                                        StructureRequest options) {
        options = BatchPlanner.normalizeChoices(pattern, options);
        var layout = pattern.expandLayout(options.repetitions().toIntArray(), options.choices());
        if (definition.getBody() instanceof PatternNode.Assembly) {
            int size = layout.getCells().size();
            var positions = new LongOpenHashSet(size);
            for (int i = 0; i < size; i++) {
                // These are local coordinates. SectionPos packs more vertical bits than BlockPos.
                int x = layout.width(i);
                int y = layout.height(i);
                int z = layout.depth(i);
                if (!positions.add(SectionPos.asLong(x, y, z)))
                    throw new IllegalArgumentException(Component.translatable("gtpm.multiblock.editor.overlap",
                            x, y, z).getString());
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
        var result = StructurePlanner.resolveStructure(scan.owner(), pending, false, BuildScope.FILL, context, materials);
        if (!result.valid()) throw new IllegalArgumentException(result.problems().getFirst().message().getString());
        var builds = ObjectList.of(result);
        var merged = PlanAssembly.mergeCells(ObjectList.of(), builds);
        var plan = new BatchPlan(ObjectList.of(), builds, merged, ObjectList.of(),
                PlanAssembly.fingerprint(ObjectList.of(), builds, merged, materials.sourceFingerprints(),
                        Object2ObjectMaps.emptyMap()));
        boolean flipped = options.flipMode();
        var links = TemplateLinks.of(layout, index -> pattern.getActualRelativeOffset(layout.width(index),
                layout.height(index), layout.depth(index), scan.front(), scan.up(), flipped));
        return new DraftPreview(definition, pattern, options, StructurePreview.canonical(scan.owner().getId(), plan),
                layout, links, StructurePatternRegistry.generation());
    }
}
