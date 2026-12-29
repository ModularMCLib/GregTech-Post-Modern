package com.modularmc.gtpm.api.multiblock.pattern.model

import net.minecraft.core.Direction

/** Orientation capabilities declared by a pattern resource. */
data class PatternOrientation(val allowMirror: Boolean, val allowExtendedFacing: Boolean) {
	internal fun accepts(front: Direction, flipped: Boolean) = (!flipped || allowMirror) && (front.axis.isHorizontal || allowExtendedFacing)

	companion object {
		@JvmStatic
		fun defaults(): PatternOrientation = PatternOrientation(false, false)
	}
}
