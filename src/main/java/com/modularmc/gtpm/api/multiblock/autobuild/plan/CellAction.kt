package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix

/**
 * Describes the exact world operation represented by a resolved pattern cell.
 */
@TransPrefix(namePrefix = "gtpm.multiblock.preview.cell.action")
enum class CellAction {
	@EnumEnUS("controller")
	@EnumZhCN("控制器")
	CONTROLLER,

	@EnumEnUS("keep")
	@EnumZhCN("保留")
	KEEP,

	@EnumEnUS("Skipped")
	@EnumZhCN("跳过")
	SKIP,

	@EnumEnUS("update direction")
	@EnumZhCN("更新方向")
	UPDATE_DIRECTION,

	@EnumEnUS("place")
	@EnumZhCN("放置")
	PLACE,

	@EnumEnUS("clear for air")
	@EnumZhCN("清空为空气")
	CLEAR_FOR_AIR,

	@EnumEnUS("demolish")
	@EnumZhCN("拆除")
	DEMOLISH_CANDIDATE,

	@EnumEnUS("ignore")
	@EnumZhCN("忽略")
	IGNORE_ANY,
}
