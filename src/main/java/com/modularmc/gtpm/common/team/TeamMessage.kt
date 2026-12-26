package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.TEAM_ERROR
import com.modularmc.gtpm.api.team.TeamErrorCode

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val MESSAGE_PREFIX = "gtpm.tooltip.team.message"

@TransPrefix(namePrefix = MESSAGE_PREFIX)
internal enum class TeamMessage {
	@Trans(source = "Recorded %s", translations = [Translation(ZH_CN, "已登记 %s")])
	REGISTERED,

	@Trans(source = "Completed at revision %s", translations = [Translation(ZH_CN, "操作成功  #%s")])
	SUCCESS,

	@Trans(source = "No visible records", translations = [Translation(ZH_CN, "暂无可见记录")])
	EMPTY,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$MESSAGE_PREFIX.$name", *arguments)

	companion object {
		fun error(code: TeamErrorCode): Component = Component.translatable("$TEAM_ERROR.${code.name}")
	}
}
