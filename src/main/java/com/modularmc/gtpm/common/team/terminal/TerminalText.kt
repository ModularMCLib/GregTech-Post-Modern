package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransPrefix(valuePrefix = TERMINAL_PREFIX)
internal enum class TerminalText {
	@Variant("title", "Team terminal", [Translation(ZH_CN, "团队终端")])
	TITLE,

	@Variant("personal", "Personal", [Translation(ZH_CN, "个人")])
	PERSONAL,

	@Variant("confirm", "Confirm", [Translation(ZH_CN, "确认操作")])
	CONFIRM,

	@Variant("updated", "Data changed. Review your selection.", [Translation(ZH_CN, "记录已更新，请重新确认")])
	UPDATED,

	@Variant("view", "Viewing", [Translation(ZH_CN, "查看")])
	VIEW,

	@Variant("browse", "Browse teams", [Translation(ZH_CN, "浏览团队")])
	BROWSE,

	@Variant("identity", "Work identity", [Translation(ZH_CN, "工作身份")])
	IDENTITY,

	@Variant("placement", "New machines will belong to %s", [Translation(ZH_CN, "新放置的机器归属 · %s")])
	PLACEMENT,

	@Variant("no_build", "%s · No placement rights", [Translation(ZH_CN, "%s · 无建造权限")])
	NO_BUILD,

	@Variant("pick", "Choose", [Translation(ZH_CN, "选择")])
	PICK,

	@Variant("menu", "All pages", [Translation(ZH_CN, "全部功能")])
	MENU,

	@Variant("more", "More", [Translation(ZH_CN, "更多")])
	MORE,

	@Variant("close", "Close", [Translation(ZH_CN, "关闭")])
	CLOSE,

	@Variant("back", "Back", [Translation(ZH_CN, "返回")])
	BACK,

	@Variant("search", "Search", [Translation(ZH_CN, "搜索")])
	SEARCH,

	@Variant("clear", "Clear", [Translation(ZH_CN, "清空")])
	CLEAR,

	@Variant("page", "%s / %s", [Translation(ZH_CN, "%s / %s")])
	PAGE,

	@Variant("scroll", "Scroll · %s–%s / %s", [Translation(ZH_CN, "滚轮浏览 · %s–%s / %s")])
	SCROLL,

	@Variant("actions", "Actions", [Translation(ZH_CN, "操作")])
	ACTIONS,

	@Variant("details", "Details", [Translation(ZH_CN, "详情")])
	DETAILS,

	@Variant("select", "Select a record", [Translation(ZH_CN, "请选择记录")])
	SELECT,

	@Variant("synced", "Synced", [Translation(ZH_CN, "已同步")])
	SYNCED,

	@Variant("loading", "Loading…", [Translation(ZH_CN, "加载中…")])
	LOADING,

	@Variant("empty", "No results", [Translation(ZH_CN, "暂无匹配记录")])
	EMPTY,

	@Variant("all", "All", [Translation(ZH_CN, "全部")])
	ALL,

	@Variant("my_teams", "Joined", [Translation(ZH_CN, "已加入")])
	MY_TEAMS,

	@Variant("offered", "Offers", [Translation(ZH_CN, "待接收")])
	OFFERED,
	;

	private val key = "$TERMINAL_PREFIX.${name.lowercase()}"

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
