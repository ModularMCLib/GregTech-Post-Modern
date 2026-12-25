package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Only narrow existing predicate candidates. No block state or placement data comes from the client. */
internal object HatchAssignments {
	@JvmStatic
	fun apply(
		cells: ObjectList<UnresolvedCell>,
		choices: Object2ObjectMap<String, ResourceLocation>,
		problems: ObjectList<BuildProblem>
	): ObjectList<UnresolvedCell> {
		var result = cells
		for (index in cells.indices) {
			val cell = cells[index]
			val id = choices[cell.cellKey.address(cell.structureName)] ?: continue
			val matches = cell.candidates.filterTo(ObjectArrayList()) {
				it.hatch && BuiltInRegistries.BLOCK.getKey(it.state.block) == id
			}
			if (matches.isEmpty()) {
				problems.add(BatchPlanner.problem(cell.worldPos, "gtpm.multiblock.autobuild.terminal.invalid_hatch", id.toString()))
				return ObjectList.of()
			}
			if (result === cells) result = ObjectArrayList(cells)
			result[index] = cell.withCandidates(matches)
		}
		return result
	}
}
