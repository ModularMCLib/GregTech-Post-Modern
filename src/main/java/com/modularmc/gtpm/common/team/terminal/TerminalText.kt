package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransPrefix(namePrefix = TERMINAL_PREFIX)
internal enum class TerminalText {
	@Trans(source = "Team terminal", translations = [Translation(ZH_CN, "团队终端")])
	TITLE,

	@Trans(source = "Personal", translations = [Translation(ZH_CN, "个人")])
	PERSONAL,

	@Trans(source = "Confirm", translations = [Translation(ZH_CN, "确认操作")])
	CONFIRM,

	@Trans(source = "Data changed. Review your selection.", translations = [Translation(ZH_CN, "记录已更新，请重新确认")])
	UPDATED,

	@Trans(source = "Viewing", translations = [Translation(ZH_CN, "查看")])
	VIEW,

	@Trans(source = "Browse teams", translations = [Translation(ZH_CN, "浏览团队")])
	BROWSE,

	@Trans(source = "Work identity", translations = [Translation(ZH_CN, "工作身份")])
	IDENTITY,

	@Trans(source = "New machines will belong to %s", translations = [Translation(ZH_CN, "新放置的机器归属 · %s")])
	PLACEMENT,

	@Trans(source = "%s · No placement rights", translations = [Translation(ZH_CN, "%s · 无建造权限")])
	NO_BUILD,

	@Trans(source = "Choose", translations = [Translation(ZH_CN, "选择")])
	PICK,

	@Trans(source = "All pages", translations = [Translation(ZH_CN, "全部功能")])
	MENU,

	@Trans(source = "More", translations = [Translation(ZH_CN, "更多")])
	MORE,

	@Trans(source = "Close", translations = [Translation(ZH_CN, "关闭")])
	CLOSE,

	@Trans(source = "Back", translations = [Translation(ZH_CN, "返回")])
	BACK,

	@Trans(source = "Search", translations = [Translation(ZH_CN, "搜索")])
	SEARCH,

	@Trans(source = "Clear", translations = [Translation(ZH_CN, "清空")])
	CLEAR,

	@Trans(source = "%s / %s", translations = [Translation(ZH_CN, "%s / %s")])
	PAGE,

	@Trans(source = "Actions", translations = [Translation(ZH_CN, "操作")])
	ACTIONS,

	@Trans(source = "Details", translations = [Translation(ZH_CN, "详情")])
	DETAILS,

	@Trans(source = "Select a record", translations = [Translation(ZH_CN, "请选择记录")])
	SELECT,

	@Trans(source = "Synced", translations = [Translation(ZH_CN, "已同步")])
	SYNCED,

	@Trans(source = "Loading…", translations = [Translation(ZH_CN, "加载中…")])
	LOADING,

	@Trans(source = "No results", translations = [Translation(ZH_CN, "暂无匹配记录")])
	EMPTY,

	@Trans(source = "All", translations = [Translation(ZH_CN, "全部")])
	ALL,

	@Trans(source = "Joined", translations = [Translation(ZH_CN, "已加入")])
	MY_TEAMS,

	@Trans(source = "Offers", translations = [Translation(ZH_CN, "待接收")])
	OFFERED,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$TERMINAL_PREFIX.$name", *arguments)
}
