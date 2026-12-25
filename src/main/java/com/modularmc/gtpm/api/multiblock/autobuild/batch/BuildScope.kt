package com.modularmc.gtpm.api.multiblock.autobuild.batch

import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectSet

/** Areas are world-oriented offsets. Hatch choices use stable pattern addresses so plans can be rotated. */
class BuildScope(
	val replace: Boolean,
	private val retained: ObjectSet<String>,
	private val area: ObjectSet<BlockPos>,
	val hatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectMaps.emptyMap()
) {
	fun includes(pos: BlockPos) = area.isEmpty() || pos in area

	fun restrict(pos: BlockPos, installed: BlockState, target: BlockState, action: CellAction): CellAction {
		if (action == CellAction.CONTROLLER || action == CellAction.KEEP || action == CellAction.IGNORE_ANY) return action
		if (!includes(pos)) return CellAction.SKIP
		if (action != CellAction.DEMOLISH_CANDIDATE) {
			if (installed.isAir) return action
			if (!replace || installed.hasBlockEntity()) return CellAction.SKIP
			if (action == CellAction.PLACE && installed.block === target.block) return CellAction.SKIP
		}
		return if (retained.isNotEmpty() && group(installed, target) in retained) CellAction.SKIP else action
	}

	companion object {
		@JvmField
		val FILL = BuildScope(false, ObjectSet.of(), ObjectSet.of())

		/** Equal endpoints denote a dismantling group. */
		@JvmStatic
		fun group(installed: BlockState, target: BlockState): String {
			val blocks = BuiltInRegistries.BLOCK
			return "${blocks.getKey(installed.block)}>${blocks.getKey(target.block)}"
		}
	}
}
