package com.modularmc.gtpm.client.gui.multiblock.terminal

import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PatternCellKey
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.common.item.behavior.TerminalBehavior

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

/** Resolve only on opening the submenu. Each model lists how many selected positions accept it. */
internal class HatchMenu(private val definition: MultiblockMachineDefinition, private val state: TerminalBehavior, private val changed: () -> Unit) {
	fun add(menu: PreviewMenu, selection: ObjectList<ResolvedStructure.Cell>) {
		val selected = Object2ObjectLinkedOpenHashMap<String, ObjectOpenHashSet<PatternCellKey>>()
		val pinned = ObjectArrayList<String>()
		var count = 0
		for (cell in selection) {
			if (cell.controller()) continue
			for ((val structureName, val cellKey, val hatchReplaceable) in cell.contributions) {
				if (!hatchReplaceable) continue
				selected.getOrPut(structureName) { ObjectOpenHashSet() }.add(cellKey)
				val address = cellKey.address(structureName)
				if (address in state.hatches) pinned.add(address)
				count++
			}
		}
		if (count == 0) return
		menu.more(terminal("hatch_pick", count)) { list ->
			if (pinned.isNotEmpty()) {
				list.item(terminal("hatch_reset", pinned.size)) {
					for (address in pinned) state.hatches.remove(address)
					changed()
				}
			}
			val positions = Object2ObjectLinkedOpenHashMap<ResourceLocation, ObjectArrayList<String>>()
			for ([name, keys] in selected) {
				val request = state.structures.getValue(name)
				val layout = definition.getPattern(name).expandLayout(request.repetitions.toIntArray(), request.choices)
				val models = Reference2ObjectOpenHashMap<PatternPredicate, ObjectLinkedOpenHashSet<ResourceLocation>>()
				val ids = CandidateExpansion.ConstraintIds()
				val problems = ObjectArrayList<BuildProblem>()
				for (cell in layout.cells) {
					val key = PatternCellKey(cell)
					if (key !in keys) continue
					val eligible = models.getOrPut(cell.predicate) {
						val candidates = CandidateExpansion.resolveCandidates(
							definition, cell.predicate, BatchPlanner.CANONICAL_FRONT, BatchPlanner.CANONICAL_UP,
							request.flipMode, ids, problems, null, layout,
						)
						val result = ObjectLinkedOpenHashSet<ResourceLocation>()
						for ((val hatch, val state) in candidates) {
							if (hatch) result.add(BuiltInRegistries.BLOCK.getKey(state.block))
						}
						result
					}
					val address = key.address(name)
					for (id in eligible) positions.getOrPut(id) { ObjectArrayList() }.add(address)
				}
			}
			for ([id, addresses] in positions) {
				val label = BuiltInRegistries.BLOCK.get(id).name.copy().append(" × ${addresses.size}")
				list.item(label, id, addresses.all { state.hatches[it] == id }) {
					for (address in addresses) state.hatches[address] = id
					state.noHatchMode = false
					changed()
				}
			}
		}
	}
}
