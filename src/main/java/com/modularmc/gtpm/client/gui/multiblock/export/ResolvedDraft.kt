package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.PendingStructure
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.ResolutionContext
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ConstraintIds
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.ConstraintLimit
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections.Companion.empty
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections.Companion.of
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Assembly
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.client.gui.multiblock.selection.TemplateLinks
import com.modularmc.gtpm.client.gui.multiblock.selection.TemplateLinks.Companion.of
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation
import com.modularmc.gtpm.data.pattern.StructurePatternResolver.rebuildPattern

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.objects.*

import java.util.function.IntFunction

/** Resolves an isolated pattern with the real planner, without replacing the registered machine or its caches. */
@Trans(key = "gtpm.multiblock.editor.overlap", source = "Module overlap at %s, %s, %s.", translations = [Translation(MinecraftLocale.ZH_CN, "模块在 %s, %s, %s 处与其他方块重叠。")])
@JvmRecord
internal data class ResolvedDraft(val definition: PatternDefinition, val pattern: MultiBlockPattern, val request: StructureRequest, val preview: ResolvedStructure, val expanded: PatternLayout, val links: TemplateLinks, val generation: Long) {
	fun withOptions(scan: StructureScan, options: StructureRequest): ResolvedDraft = resolve(scan, definition, pattern, options)

	/** Resolve every hit in one pass over the packed layout. Keep the primary selection first. */
	fun locate(scan: StructureScan, selected: ObjectList<ResolvedStructure.Cell>): ObjectList<PatternLayoutCell> {
		if (selected.isEmpty()) return ObjectList.of<PatternLayoutCell>()
		val width = pattern.getActualRelativeOffset(1, 0, 0, scan.front, scan.up, request.flipMode)
		val height = pattern.getActualRelativeOffset(0, 1, 0, scan.front, scan.up, request.flipMode)
		val depth = pattern.getActualRelativeOffset(0, 0, 1, scan.front, scan.up, request.flipMode)
		val hits = LongOpenHashSet(selected.size)
		var primary: Long = 0
		for (i in selected.indices) {
			val local: BlockPos = StructureScan.Companion.project(selected.get(i).relativePos, width, height, depth)
			val key = SectionPos.asLong(local.x, local.y, local.z)
			if (i == 0) primary = key
			hits.add(key)
		}
		val result = ObjectArrayList<PatternLayoutCell>(hits.size)
		var i = 0
		while (i < expanded.cells.size && !hits.isEmpty()) {
			val key = SectionPos.asLong(expanded.width(i), expanded.height(i), expanded.depth(i))
			if (!hits.remove(key)) {
				i++
				continue
			}
			val cell = expanded.cells.get(i)
			if (key == primary) {
				result.addFirst(cell)
			} else {
				result.add(cell)
			}
			i++
		}
		require(hits.isEmpty()) { Component.translatable("gtpm.multiblock.editor.stale").string }
		return result
	}

	companion object {
		private fun rebuild(scan: StructureScan, definition: PatternDefinition): MultiBlockPattern {
			val key = definition.key
			return rebuildPattern(
				scan.owner,
				key,
				scan.owner.getPattern(key.structureName),
				definition,
			)
		}

		fun restore(scan: StructureScan, saved: RecentScanDraft): ResolvedDraft = resolve(scan, saved.definition, rebuild(scan, saved.definition), saved.request)

		@JvmOverloads
		fun compile(scan: StructureScan, definition: PatternDefinition, previous: ResolvedDraft? = null): ResolvedDraft {
			val pattern: MultiBlockPattern = rebuild(scan, definition)
			val counts = Object2IntOpenHashMap<String>()
			var choices = empty()
			if (previous != null) {
				// Inserting a section renumbers repeats. An assembly also changes the paths of its host's branches.
				for (repeat in previous.pattern.getRepeatDescriptors()) {
					counts.put(
						repeat.id,
						previous.request.repetitions.getInt(repeat.index),
					)
				}
				choices = of(previous.request.choices)
				for (branch in previous.pattern.getChoiceDescriptors()) {
					val value = choices.get(branch.path)
					if (value != null) choices = choices.with(branch.id, value)
				}
			}
			val repetitions = IntArrayList(pattern.getRepeatDescriptors().size)
			for (repeat in pattern.getRepeatDescriptors()) {
				val count = counts.getOrDefault(repeat.id, repeat.minimum)
				repetitions.add(Math.clamp(count.toLong(), repeat.minimum, repeat.maximum))
			}
			val options = StructureRequest(
				definition.key.structureName,
				repetitions,
				Object2ObjectMaps.emptyMap<String, ResourceLocation>(),
				false,
				StructureOperation.BUILD,
				choices,
			)
			return resolve(scan, definition, pattern, options)
		}

		private fun resolve(scan: StructureScan, definition: PatternDefinition, pattern: MultiBlockPattern, options: StructureRequest): ResolvedDraft {
			var options = options
			options = BatchPlanner.normalizeChoices(pattern, options)
			val layout = pattern.expandLayout(options.repetitions.toIntArray(), options.choices)
			if (definition.body is Assembly) {
				val size = layout.cells.size
				val positions = LongOpenHashSet(size)
				for (i in 0..<size) {
					// These are local coordinates. SectionPos packs more vertical bits than BlockPos.
					val x = layout.width(i)
					val y = layout.height(i)
					val z = layout.depth(i)
					require(positions.add(SectionPos.asLong(x, y, z))) {
						Component.translatable(
							"gtpm.multiblock.editor.overlap",
							x,
							y,
							z,
						).string
					}
				}
			}
			val context = ResolutionContext(
				null,
				null,
				null,
				BlockPos.ZERO,
				scan.front,
				scan.up,
				true,
				true,
			)
			val problems = ObjectArrayList<BuildProblem>()
			val requirements = ObjectArrayList<ConstraintLimit>()
			val cells = CandidateExpansion.expandStructure(
				scan.owner,
				pattern,
				options,
				context,
				ConstraintIds(),
				requirements,
				problems,
			)
			val pending = PendingStructure(options, options.repetitions, cells, requirements, problems)
			val materials = MaterialAllocation.create(
				ObjectList.of<MaterialRequest.Result>(),
				ObjectList.of<MaterialKey>(),
				context,
				true,
			)
			val result =
				StructurePlanner.resolveStructure(scan.owner, pending, false, BuildScope.FILL, context, materials)
			require(result.valid()) { result.problems.first().message.string }
			val builds = ObjectList.of<StructurePlan>(result)
			val merged =
				PlanAssembly.mergeCells(ObjectList.of<StructurePlan>(), builds)
			val plan = BatchPlan(
				ObjectList.of<StructurePlan>(),
				builds,
				merged,
				ObjectList.of<BuildProblem>(),
				PlanAssembly.fingerprint(
					ObjectList.of<StructurePlan>(),
					builds,
					merged,
					materials.sourceFingerprints(),
					Object2ObjectMaps.emptyMap<MaterialKey, BatchResolution.MaterialAllocation>(),
				),
			)
			val flipped = options.flipMode
			val links = of(
				layout,
				IntFunction { index: Int ->
					pattern.getActualRelativeOffset(
						layout.width(index),
						layout.height(index),
						layout.depth(index),
						scan.front,
						scan.up,
						flipped,
					)
				},
			)
			return ResolvedDraft(
				definition,
				pattern,
				options,
				ResolvedStructure.canonical(scan.owner.id, plan),
				layout,
				links,
				generation(),
			)
		}
	}
}
