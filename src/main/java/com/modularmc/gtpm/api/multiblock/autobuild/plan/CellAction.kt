package com.modularmc.gtpm.api.multiblock.autobuild.plan

/**
 * Describes the exact world operation represented by a resolved pattern cell.
 */
enum class CellAction {
	CONTROLLER,
	KEEP,
	SKIP,
	UPDATE_DIRECTION,
	PLACE,
	CLEAR_FOR_AIR,
	DEMOLISH_CANDIDATE,
	IGNORE_ANY,
}
