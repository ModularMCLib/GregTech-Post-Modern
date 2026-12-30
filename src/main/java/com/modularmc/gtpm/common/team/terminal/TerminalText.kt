package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.data.lang.EnumText
import com.modularmc.gtpm.data.lang.enumKey

import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransPrefix(namePrefix = TERMINAL_PREFIX)
internal enum class TerminalText {
	@EnumText("Team terminal", "团队终端")
	TITLE,

	@EnumText("Personal", "个人")
	PERSONAL,

	@EnumText("Confirm", "确认操作")
	CONFIRM,

	@EnumText("Data changed. Review your selection.", "记录已更新，请重新确认")
	UPDATED,

	@EnumText("Viewing", "查看")
	VIEW,

	@EnumText("Browse teams", "浏览团队")
	BROWSE,

	@EnumText("Work identity", "工作身份")
	IDENTITY,

	@EnumText("New machines will belong to %s", "新放置的机器归属 · %s")
	PLACEMENT,

	@EnumText("%s · No placement rights", "%s · 无建造权限")
	NO_BUILD,

	@EnumText("Choose", "选择")
	PICK,

	@EnumText("All pages", "全部功能")
	MENU,

	@EnumText("More", "更多")
	MORE,

	@EnumText("Close", "关闭")
	CLOSE,

	@EnumText("Back", "返回")
	BACK,

	@EnumText("Search", "搜索")
	SEARCH,

	@EnumText("Separate terms with spaces to match all. Use name: for names and id: for IDs.", "空格分隔的条件需全部匹配。用 name: 搜名称，id: 搜编号或标识。")
	SEARCH_HELP,

	@EnumText("Clear", "清空")
	CLEAR,

	@EnumText("%s / %s", "%s / %s")
	PAGE,

	@EnumText("Scroll · %s–%s / %s", "滚轮浏览 · %s–%s / %s")
	SCROLL,

	@EnumText("Actions", "操作")
	ACTIONS,

	@EnumText("Details", "详情")
	DETAILS,

	@EnumText("Select a record", "请选择记录")
	SELECT,

	@EnumText("Synced", "已同步")
	SYNCED,

	@EnumText("Loading…", "加载中…")
	LOADING,

	@EnumText("No results", "暂无匹配记录")
	EMPTY,

	@EnumText("All", "全部")
	ALL,

	@EnumText("Joined", "已加入")
	MY_TEAMS,

	@EnumText("Offers", "待接收")
	OFFERED,
	;

	private val key = enumKey(TERMINAL_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
