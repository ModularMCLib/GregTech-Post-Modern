package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

/**
 * Describes the exact world operation represented by a resolved pattern cell.
 */
enum class CellAction {
	@Trans(key = "gtpm.multiblock.preview.cell.action.controller", source = "controller", translations = [Translation(MinecraftLocale.ZH_CN, "控制器")])
	CONTROLLER,

	@Trans(key = "gtpm.multiblock.preview.cell.action.keep", source = "keep", translations = [Translation(MinecraftLocale.ZH_CN, "保留")])
	KEEP,

	@Trans(key = "gtpm.multiblock.preview.cell.action.skip", source = "Skipped", translations = [Translation(MinecraftLocale.ZH_CN, "跳过")])
	SKIP,

	@Trans(key = "gtpm.multiblock.preview.cell.action.update_direction", source = "update direction", translations = [Translation(MinecraftLocale.ZH_CN, "更新方向")])
	UPDATE_DIRECTION,

	@Trans(key = "gtpm.multiblock.preview.cell.action.place", source = "place", translations = [Translation(MinecraftLocale.ZH_CN, "放置")])
	PLACE,

	@Trans(key = "gtpm.multiblock.preview.cell.action.clear_for_air", source = "clear for air", translations = [Translation(MinecraftLocale.ZH_CN, "清空为空气")])
	CLEAR_FOR_AIR,

	@Trans(key = "gtpm.multiblock.preview.cell.action.demolish_candidate", source = "demolish", translations = [Translation(MinecraftLocale.ZH_CN, "拆除")])
	DEMOLISH_CANDIDATE,

	@Trans(key = "gtpm.multiblock.preview.cell.action.ignore_any", source = "ignore", translations = [Translation(MinecraftLocale.ZH_CN, "忽略")])
	IGNORE_ANY,
}
