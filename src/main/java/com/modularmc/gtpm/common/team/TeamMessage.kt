package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.TEAM_ERROR
import com.modularmc.gtpm.api.team.TeamErrorCode

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

private const val MESSAGE_PREFIX = "gtpm.tooltip.team.message"

@TransVariants(
	keyPrefix = MESSAGE_PREFIX,
	value = [
		Variant("registered", "Recorded %s", [Translation(ZH_CN, "已登记 %s")]),
		Variant("success", "Completed at revision %s", [Translation(ZH_CN, "操作成功  #%s")]),
		Variant("empty", "No visible records", [Translation(ZH_CN, "暂无可见记录")]),
	],
)
internal enum class TeamMessage {
	REGISTERED,
	SUCCESS,
	EMPTY,
	;

	private val key = "$MESSAGE_PREFIX.${name.lowercase()}"

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)

	companion object {
		fun error(code: TeamErrorCode): Component = Component.translatable("$TEAM_ERROR.${code.name.lowercase()}")
	}
}
