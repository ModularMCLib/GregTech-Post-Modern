package com.modularmc.gtpm.api.multiblock.pattern.layout

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternAxes
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection

/** A dimension of the definition, before the controller-relative axes are applied. */
enum class PatternAxis {
	DEPTH,
	HEIGHT,
	WIDTH,
	;

	internal fun relativeTo(axes: PatternAxes): PatternAxis = when (this) {
		DEPTH -> of(axes.depth)
		HEIGHT -> of(axes.height)
		WIDTH -> of(axes.width)
	}

	companion object {
		@JvmStatic
		fun of(direction: PatternDirection): PatternAxis = when {
			direction.isDepth() -> DEPTH
			direction.isHeight() -> HEIGHT
			else -> WIDTH
		}
	}
}
