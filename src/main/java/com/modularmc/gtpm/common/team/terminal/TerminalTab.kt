package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.network.chat.Component

private const val PAGE_PREFIX = "gtpm.tooltip.team.page"

@TransPrefix(valuePrefix = PAGE_PREFIX)
internal object TerminalTab {
	@field:EnUS("Teams")
	@field:ZhCN("我的团队")
	const val TEAMS = "teams"

	@field:EnUS("Overview")
	@field:ZhCN("组织档案")
	const val OVERVIEW = "overview"

	@field:EnUS("Members")
	@field:ZhCN("人员与邀请")
	const val PEOPLE = "people"

	@field:EnUS("Structure")
	@field:ZhCN("部门与岗位")
	const val TREE = "tree"

	@field:EnUS("Access")
	@field:ZhCN("角色与授权")
	const val ROLES = "roles"

	@field:EnUS("Assets")
	@field:ZhCN("资产台账")
	const val ASSETS = "assets"

	@field:EnUS("Requests")
	@field:ZhCN("审批中心")
	const val APPROVAL = "approval"

	@field:EnUS("Relations")
	@field:ZhCN("集团与联盟")
	const val RELATIONS = "relations"

	@field:EnUS("Bindings")
	@field:ZhCN("外部绑定")
	const val EXTERNAL = "external"

	@field:EnUS("Archive")
	@field:ZhCN("归档处置")
	const val ARCHIVE = "archive"

	@field:EnUS("Audit")
	@field:ZhCN("审计记录")
	const val AUDIT = "audit"

	@field:EnUS("Research")
	@field:ZhCN("科研权益")
	const val RESEARCH = "research"

	val order = listOf(TEAMS, OVERVIEW, PEOPLE, TREE, ROLES, ASSETS, APPROVAL, RELATIONS, EXTERNAL, ARCHIVE, AUDIT, RESEARCH)

	fun label(id: String): Component = Component.translatable("$PAGE_PREFIX.$id")
}
