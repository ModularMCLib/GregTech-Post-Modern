package com.modularmc.gtpm.api.multiblock.preview

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix

/** Only the server may announce progress or completion. Movement reports are cosmetic. */
@TransPrefix(namePrefix = "gtpm.multiblock.construction")
internal enum class ConstructionPhase {
	@EnumEnUS("Obstructed")
	@EnumZhCN("有阻挡")
	BLOCKED,

	@EnumEnUS("Ready to place")
	@EnumZhCN("可放置")
	CLEAR,

	@EnumEnUS("Positioning")
	@EnumZhCN("基建定位中")
	LOCATING,

	@EnumEnUS("Building")
	@EnumZhCN("施工中")
	BUILDING,

	@EnumEnUS("Complete")
	@EnumZhCN("完成")
	COMPLETE,
}
