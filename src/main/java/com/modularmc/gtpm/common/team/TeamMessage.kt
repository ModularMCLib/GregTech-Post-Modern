package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.TEAM_ERROR
import com.modularmc.gtpm.api.team.TeamErrorCode
import com.modularmc.gtpm.data.lang.EnumText
import com.modularmc.gtpm.data.lang.enumKey

import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component

private const val MESSAGE_PREFIX = "gtpm.tooltip.team.message"

@TransPrefix(namePrefix = MESSAGE_PREFIX)
internal enum class TeamMessage {
	@EnumText("Recorded %s", "已登记 %s")
	REGISTERED,

	@EnumText("Completed at revision %s", "操作成功  #%s")
	SUCCESS,

	@EnumText("No visible records", "暂无可见记录")
	EMPTY,
	;

	private val key = enumKey(MESSAGE_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)

	companion object {
		fun error(code: TeamErrorCode): Component = Component.translatable(enumKey(TEAM_ERROR, code.name))
	}
}
