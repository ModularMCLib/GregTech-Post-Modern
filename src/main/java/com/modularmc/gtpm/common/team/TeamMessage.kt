package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.TEAM_ERROR
import com.modularmc.gtpm.api.team.TeamErrorCode

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.enumKey

import net.minecraft.network.chat.Component

private const val MESSAGE_PREFIX = "gtpm.tooltip.team.message"

@TransPrefix(namePrefix = MESSAGE_PREFIX)
internal enum class TeamMessage {
	@EnumEnUS("Recorded %s")
	@EnumZhCN("已登记 %s")
	REGISTERED,

	@EnumEnUS("Completed at revision %s")
	@EnumZhCN("操作成功  #%s")
	SUCCESS,

	@EnumEnUS("No visible records")
	@EnumZhCN("暂无可见记录")
	EMPTY,
	;

	private val key = enumKey(MESSAGE_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)

	companion object {
		fun error(code: TeamErrorCode): Component = Component.translatable(enumKey(TEAM_ERROR, code.name))
	}
}
