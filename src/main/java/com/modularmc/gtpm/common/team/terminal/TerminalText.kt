package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransVariants(
	keyPrefix = TERMINAL_PREFIX,
	value = [
		Variant("title", "Team terminal", [Translation(ZH_CN, "团队终端")]),
		Variant("personal", "Personal", [Translation(ZH_CN, "个人")]),
		Variant("confirm", "Confirm", [Translation(ZH_CN, "确认操作")]),
		Variant("updated", "Data changed. Review your selection.", [Translation(ZH_CN, "记录已更新，请重新确认")]),
		Variant("view", "Viewing", [Translation(ZH_CN, "查看")]),
		Variant("browse", "Browse teams", [Translation(ZH_CN, "浏览团队")]),
		Variant("identity", "Work identity", [Translation(ZH_CN, "工作身份")]),
		Variant("placement", "New machines will belong to %s", [Translation(ZH_CN, "新放置的机器归属 · %s")]),
		Variant("no_build", "%s · No placement rights", [Translation(ZH_CN, "%s · 无建造权限")]),
		Variant("pick", "Choose", [Translation(ZH_CN, "选择")]),
		Variant("menu", "All pages", [Translation(ZH_CN, "全部功能")]),
		Variant("more", "More", [Translation(ZH_CN, "更多")]),
		Variant("close", "Close", [Translation(ZH_CN, "关闭")]),
		Variant("back", "Back", [Translation(ZH_CN, "返回")]),
		Variant("search", "Search", [Translation(ZH_CN, "搜索")]),
		Variant("clear", "Clear", [Translation(ZH_CN, "清空")]),
		Variant("page", "%s / %s", [Translation(ZH_CN, "%s / %s")]),
		Variant("scroll", "Scroll · %s–%s / %s", [Translation(ZH_CN, "滚轮浏览 · %s–%s / %s")]),
		Variant("actions", "Actions", [Translation(ZH_CN, "操作")]),
		Variant("details", "Details", [Translation(ZH_CN, "详情")]),
		Variant("select", "Select a record", [Translation(ZH_CN, "请选择记录")]),
		Variant("synced", "Synced", [Translation(ZH_CN, "已同步")]),
		Variant("loading", "Loading…", [Translation(ZH_CN, "加载中…")]),
		Variant("empty", "No results", [Translation(ZH_CN, "暂无匹配记录")]),
		Variant("all", "All", [Translation(ZH_CN, "全部")]),
		Variant("my_teams", "Joined", [Translation(ZH_CN, "已加入")]),
		Variant("offered", "Offers", [Translation(ZH_CN, "待接收")]),
	],
)
internal enum class TerminalText {
	TITLE,
	PERSONAL,
	CONFIRM,
	UPDATED,
	VIEW,
	BROWSE,
	IDENTITY,
	PLACEMENT,
	NO_BUILD,
	PICK,
	MENU,
	MORE,
	CLOSE,
	BACK,
	SEARCH,
	CLEAR,
	PAGE,
	SCROLL,
	ACTIONS,
	DETAILS,
	SELECT,
	SYNCED,
	LOADING,
	EMPTY,
	ALL,
	MY_TEAMS,
	OFFERED,
	;

	private val key = "$TERMINAL_PREFIX.${name.lowercase()}"

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
