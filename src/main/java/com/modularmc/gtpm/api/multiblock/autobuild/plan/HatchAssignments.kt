package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Only narrow existing predicate candidates. No block state or placement data comes from the client. */
internal object HatchAssignments {
	@field:Trans(source = "This position does not accept %s. Reset hatch choices.", translations = [Translation(MinecraftLocale.ZH_CN, "该位置不接受 %s，请重置仓室选型")])
	private const val INVALID_HATCH = "gtpm.multiblock.autobuild.terminal.invalid_hatch"

	@JvmStatic
	fun apply(cells: ObjectList<UnresolvedCell>, choices: Object2ObjectMap<String, ResourceLocation>, problems: ObjectList<BuildProblem>): ObjectList<UnresolvedCell> {
		var result = cells
		for (index in cells.indices) {
			val cell = cells[index]
			val id = choices[cell.cellKey.address(cell.structureName)] ?: continue
			val matches = cell.candidates.filterTo(ObjectArrayList()) {
				it.hatch && BuiltInRegistries.BLOCK.getKey(it.state.block) == id
			}
			if (matches.isEmpty()) {
				problems.add(BatchPlanner.problem(cell.worldPos, INVALID_HATCH, id.toString()))
				return ObjectList.of()
			}
			if (result === cells) result = ObjectArrayList(cells)
			result[index] = cell.withCandidates(matches)
		}
		return result
	}
}
