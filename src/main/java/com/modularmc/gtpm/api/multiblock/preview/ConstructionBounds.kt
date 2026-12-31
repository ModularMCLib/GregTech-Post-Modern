package com.modularmc.gtpm.api.multiblock.preview

import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.phys.AABB

/** Inclusive corners relative to the controller, before a placement rotation. */
internal class ConstructionBounds private constructor(val low: BlockPos, val high: BlockPos) {
	fun at(anchor: BlockPos, rotation: Rotation = Rotation.NONE): AABB = AABB.encapsulatingFullBlocks(anchor.offset(low.rotate(rotation)), anchor.offset(high.rotate(rotation)))

	companion object {
		fun of(positions: Sequence<BlockPos>): ConstructionBounds {
			val box = BoundingBox.encapsulatingPositions((sequenceOf(BlockPos.ZERO) + positions).asIterable()).orElseThrow()
			return ConstructionBounds(BlockPos(box.minX(), box.minY(), box.minZ()), BlockPos(box.maxX(), box.maxY(), box.maxZ()))
		}

		fun of(preview: ResolvedStructure, selected: Set<String>? = null) = of(
			preview.cells.asSequence().filter { cell ->
				cell.contributions.any { (val action, val structureName) -> action != CellAction.IGNORE_ANY && (selected == null || structureName in selected) }
			}.map { it.relativePos },
		)
	}
}
