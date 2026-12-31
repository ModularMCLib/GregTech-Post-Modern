package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.enumKey

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransPrefix(namePrefix = TERMINAL_PREFIX)
internal enum class TerminalText {
	@EnumEnUS("Team terminal")
	@EnumZhCN("团队终端")
	TITLE,

	@EnumEnUS("Personal")
	@EnumZhCN("个人")
	PERSONAL,

	@EnumEnUS("Confirm")
	@EnumZhCN("确认操作")
	CONFIRM,

	@EnumEnUS("Data changed. Review your selection.")
	@EnumZhCN("记录已更新，请重新确认")
	UPDATED,

	@EnumEnUS("Viewing")
	@EnumZhCN("查看")
	VIEW,

	@EnumEnUS("Browse teams")
	@EnumZhCN("浏览团队")
	BROWSE,

	@EnumEnUS("Work identity")
	@EnumZhCN("工作身份")
	IDENTITY,

	@EnumEnUS("New machines will belong to %s")
	@EnumZhCN("新放置的机器归属 · %s")
	PLACEMENT,

	@EnumEnUS("%s · No placement rights")
	@EnumZhCN("%s · 无建造权限")
	NO_BUILD,

	@EnumEnUS("Choose")
	@EnumZhCN("选择")
	PICK,

	@EnumEnUS("All pages")
	@EnumZhCN("全部功能")
	MENU,

	@EnumEnUS("More")
	@EnumZhCN("更多")
	MORE,

	@EnumEnUS("Close")
	@EnumZhCN("关闭")
	CLOSE,

	@EnumEnUS("Back")
	@EnumZhCN("返回")
	BACK,

	@EnumEnUS("Search")
	@EnumZhCN("搜索")
	SEARCH,

	@EnumEnUS("Separate terms with spaces to match all. Use name: for names and id: for IDs.")
	@EnumZhCN("空格分隔的条件需全部匹配。用 name: 搜名称，id: 搜编号或标识。")
	SEARCH_HELP,

	@EnumEnUS("Clear")
	@EnumZhCN("清空")
	CLEAR,

	@EnumEnUS("%s / %s")
	@EnumZhCN("%s / %s")
	PAGE,

	@EnumEnUS("Scroll · %s–%s / %s")
	@EnumZhCN("滚轮浏览 · %s–%s / %s")
	SCROLL,

	@EnumEnUS("Actions")
	@EnumZhCN("操作")
	ACTIONS,

	@EnumEnUS("Details")
	@EnumZhCN("详情")
	DETAILS,

	@EnumEnUS("Select a record")
	@EnumZhCN("请选择记录")
	SELECT,

	@EnumEnUS("Synced")
	@EnumZhCN("已同步")
	SYNCED,

	@EnumEnUS("Loading…")
	@EnumZhCN("加载中…")
	LOADING,

	@EnumEnUS("No results")
	@EnumZhCN("暂无匹配记录")
	EMPTY,

	@EnumEnUS("All")
	@EnumZhCN("全部")
	ALL,

	@EnumEnUS("Joined")
	@EnumZhCN("已加入")
	MY_TEAMS,

	@EnumEnUS("Offers")
	@EnumZhCN("待接收")
	OFFERED,
	;

	private val key = enumKey(TERMINAL_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
