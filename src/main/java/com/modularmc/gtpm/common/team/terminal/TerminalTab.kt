package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val PAGE_PREFIX = "gtpm.tooltip.team.page"

@TransPrefix(valuePrefix = PAGE_PREFIX)
internal object TerminalTab {
	@field:Trans(source = "Teams", translations = [Translation(ZH_CN, "我的团队")])
	const val TEAMS = "teams"

	@field:Trans(source = "Overview", translations = [Translation(ZH_CN, "组织档案")])
	const val OVERVIEW = "overview"

	@field:Trans(source = "Members", translations = [Translation(ZH_CN, "人员与邀请")])
	const val PEOPLE = "people"

	@field:Trans(source = "Structure", translations = [Translation(ZH_CN, "部门与岗位")])
	const val TREE = "tree"

	@field:Trans(source = "Access", translations = [Translation(ZH_CN, "角色与授权")])
	const val ROLES = "roles"

	@field:Trans(source = "Assets", translations = [Translation(ZH_CN, "资产台账")])
	const val ASSETS = "assets"

	@field:Trans(source = "Requests", translations = [Translation(ZH_CN, "审批中心")])
	const val APPROVAL = "approval"

	@field:Trans(source = "Relations", translations = [Translation(ZH_CN, "集团与联盟")])
	const val RELATIONS = "relations"

	@field:Trans(source = "Bindings", translations = [Translation(ZH_CN, "外部绑定")])
	const val EXTERNAL = "external"

	@field:Trans(source = "Archive", translations = [Translation(ZH_CN, "归档处置")])
	const val ARCHIVE = "archive"

	@field:Trans(source = "Audit", translations = [Translation(ZH_CN, "审计记录")])
	const val AUDIT = "audit"

	@field:Trans(source = "Research", translations = [Translation(ZH_CN, "科研权益")])
	const val RESEARCH = "research"

	val order = listOf(TEAMS, OVERVIEW, PEOPLE, TREE, ROLES, ASSETS, APPROVAL, RELATIONS, EXTERNAL, ARCHIVE, AUDIT, RESEARCH)

	fun label(id: String): Component = Component.translatable("$PAGE_PREFIX.$id")
}
