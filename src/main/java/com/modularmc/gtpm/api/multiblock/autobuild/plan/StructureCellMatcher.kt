package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.MultiblockState
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction

/** Observe one structure on the level thread without reserving counts or running formation callbacks. */
class StructureCellMatcher @JvmOverloads constructor(controller: MultiblockControllerMachine, name: String, private val flipped: Boolean, private val front: Direction = controller.frontFacing) : AutoCloseable {
	private val up = controller.upwardsFacing
	private val state = MultiblockState(controller.level, controller.blockPos, name).apply {
		clean()
		isNeededFlip = flipped
	}

	fun matches(pos: BlockPos, predicate: PatternPredicate): Boolean {
		if (predicate.isAny() || predicate.isAir() || pos == state.controllerPos ||
			!state.update(pos, predicate) || state.blockState.isAir
		) {
			return false
		}
		state.io = IO.BOTH
		if (!predicate.observePosition(state).matched) return false
		val direction = predicate.getDirection(state, front, up, flipped) ?: return true
		return MultiBlockPattern.matchesDirectionalState(state.blockState, direction)
	}

	override fun close() = state.closeReadTracking()
}
