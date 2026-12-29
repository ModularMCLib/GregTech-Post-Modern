package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

private const val FORM_PREFIX = "gtpm.tooltip.team.form"

@TransPrefix(valuePrefix = FORM_PREFIX)
internal enum class FormLabel {
	@Variant("name", "Name", [Translation(ZH_CN, "名称")])
	NAME,

	@Variant("tag", "Tag", [Translation(ZH_CN, "简称")])
	TAG,

	@Variant("description", "Description", [Translation(ZH_CN, "简介")])
	DESCRIPTION,

	@Variant("admission", "Admission", [Translation(ZH_CN, "加入方式")])
	ADMISSION,

	@Variant("visibility", "Visibility", [Translation(ZH_CN, "可见性")])
	VISIBILITY,

	@Variant("player", "Player", [Translation(ZH_CN, "玩家")])
	PLAYER,

	@Variant("membership", "Membership", [Translation(ZH_CN, "主职或兼职")])
	MEMBERSHIP,

	@Variant("decision", "Decision", [Translation(ZH_CN, "决定")])
	DECISION,

	@Variant("add", "Add", [Translation(ZH_CN, "添加")])
	ADD,

	@Variant("remove", "Remove", [Translation(ZH_CN, "移除")])
	REMOVE,

	@Variant("quorum", "Votes needed", [Translation(ZH_CN, "所需票数")])
	QUORUM,

	@Variant("parent", "Parent", [Translation(ZH_CN, "上级部门")])
	PARENT,

	@Variant("department", "Department", [Translation(ZH_CN, "部门")])
	DEPARTMENT,

	@Variant("position", "Position", [Translation(ZH_CN, "岗位")])
	POSITION,

	@Variant("project", "Project", [Translation(ZH_CN, "项目")])
	PROJECT,

	@Variant("role", "Role ID", [Translation(ZH_CN, "角色键")])
	ROLE,

	@Variant("permission", "Permission", [Translation(ZH_CN, "权限")])
	PERMISSION,

	@Variant("permissions", "Permissions", [Translation(ZH_CN, "权限列表")])
	PERMISSIONS,

	@Variant("scope", "Scope", [Translation(ZH_CN, "范围")])
	SCOPE,

	@Variant("until", "Expires (ms)", [Translation(ZH_CN, "到期时间戳")])
	UNTIL,

	@Variant("use", "Use machines", [Translation(ZH_CN, "使用机器")])
	USE,

	@Variant("break", "Dismantle", [Translation(ZH_CN, "拆除机器")])
	BREAK,

	@Variant("category", "Category", [Translation(ZH_CN, "分类")])
	CATEGORY,

	@Variant("side", "Side", [Translation(ZH_CN, "端口面")])
	SIDE,

	@Variant("any", "Any side", [Translation(ZH_CN, "任意面")])
	ANY,

	@Variant("unsided", "Unsided", [Translation(ZH_CN, "无方向")])
	UNSIDED,

	@Variant("medium", "Medium", [Translation(ZH_CN, "介质")])
	MEDIUM,

	@Variant("item", "Items", [Translation(ZH_CN, "物品")])
	ITEM,

	@Variant("fluid", "Fluids", [Translation(ZH_CN, "流体")])
	FLUID,

	@Variant("energy", "Energy", [Translation(ZH_CN, "能量")])
	ENERGY,

	@Variant("laser", "Laser", [Translation(ZH_CN, "激光")])
	LASER,

	@Variant("flow", "Flow", [Translation(ZH_CN, "流向")])
	FLOW,

	@Variant("in", "Input", [Translation(ZH_CN, "输入")])
	IN,

	@Variant("out", "Output", [Translation(ZH_CN, "输出")])
	OUT,

	@Variant("rule", "Rule", [Translation(ZH_CN, "规则")])
	RULE,

	@Variant("inherit", "Inherit", [Translation(ZH_CN, "继承")])
	INHERIT,

	@Variant("restore", "Restore", [Translation(ZH_CN, "恢复")])
	RESTORE,

	@Variant("target", "Recipient", [Translation(ZH_CN, "接收方")])
	TARGET,

	@Variant("team", "Team", [Translation(ZH_CN, "团队")])
	TEAM,

	@Variant("alliance", "Alliance ID", [Translation(ZH_CN, "联盟键")])
	ALLIANCE,

	@Variant("provider", "Provider", [Translation(ZH_CN, "提供者")])
	PROVIDER,

	@Variant("external", "External ID", [Translation(ZH_CN, "外部团队 ID")])
	EXTERNAL,

	@Variant("operation", "Operation", [Translation(ZH_CN, "业务操作")])
	OPERATION,

	@Variant("arguments", "Arguments", [Translation(ZH_CN, "参数")])
	ARGUMENTS,

	@Variant("optional", "Optional", [Translation(ZH_CN, "选填")])
	OPTIONAL,

	@Variant("required", "Check the field marked in red.", [Translation(ZH_CN, "请检查标红的字段。")])
	REQUIRED,

	@Variant("next", "Review", [Translation(ZH_CN, "核对操作")])
	NEXT,

	@Variant("direct", "Takes effect directly", [Translation(ZH_CN, "直接执行")])
	DIRECT,

	@Variant("review", "Requires approval by another reviewer", [Translation(ZH_CN, "需其他审批人通过后执行")])
	REVIEW,

	@Variant("public_warning", "Everyone can use, configure and dismantle this machine. Inventory and channel access stay restricted.", [Translation(ZH_CN, "公开后任何人均可操作、配置和拆除机器，库存与频道权限不变。")])
	PUBLIC_WARNING,

	@Variant("offer_warning", "Ownership changes only when the recipient accepts.", [Translation(ZH_CN, "接收方确认后才会变更归属。")])
	OFFER_WARNING,

	@Variant("archive_warning", "Memberships end. Unplanned private machines are frozen and public machines stay public.", [Translation(ZH_CN, "归档将结束成员关系。未指定计划的私有机器冻结，已公开的机器保持公开。")])
	ARCHIVE_WARNING,

	@Variant("project_warning", "This will remove the project and its participant list.", [Translation(ZH_CN, "确认后将撤销整个项目及其参与关系。")])
	PROJECT_WARNING,

	@Variant("primary_warning", "A new primary team becomes your work identity. Existing machines keep their owner.", [Translation(ZH_CN, "获得主职后工作身份将切到该队，已有机器归属不变。")])
	PRIMARY_WARNING,

	@Variant("unbind_warning", "Members relying on this binding will lose their team access.", [Translation(ZH_CN, "仅通过此绑定加入的成员将失去团队权限。")])
	UNBIND_WARNING,

	@Variant("scope_hint", "* for all, or pick one machine", [Translation(ZH_CN, "* 为全部，或选择设备")])
	SCOPE_HINT,

	@Variant("time_hint", "0 for permanent, or Unix milliseconds", [Translation(ZH_CN, "0 为永久，或输入毫秒时间戳")])
	TIME_HINT,

	@Variant("copy", "Copy ID", [Translation(ZH_CN, "复制 ID")])
	COPY,

	@Variant("copied", "ID copied", [Translation(ZH_CN, "已复制 ID")])
	COPIED,

	@Variant("choose_player", "Choose online or enter a UUID", [Translation(ZH_CN, "选择在线玩家或输入 UUID")])
	CHOOSE_PLAYER,

	@Variant("choose_permission", "Choose or enter a permission ID", [Translation(ZH_CN, "选择或输入权限键")])
	CHOOSE_PERMISSION,

	@Variant("track", "Keep tracking", [Translation(ZH_CN, "持续跟踪")])
	TRACK,

	@Variant("waiting", "Requires acceptance", [Translation(ZH_CN, "等待对方确认")])
	WAITING,

	@Variant("review_vote", "Cast a vote for this request", [Translation(ZH_CN, "对本次申请投票")])
	REVIEW_VOTE,

	@Variant("period", "Duration", [Translation(ZH_CN, "有效期")])
	PERIOD,

	@Variant("time_1h", "1 hour", [Translation(ZH_CN, "1 小时")])
	TIME_1H,

	@Variant("time_2h", "2 hours", [Translation(ZH_CN, "2 小时")])
	TIME_2H,

	@Variant("time_1d", "1 day", [Translation(ZH_CN, "1 天")])
	TIME_1D,

	@Variant("time_7d", "7 days", [Translation(ZH_CN, "7 天")])
	TIME_7D,

	@Variant("recipient_hint", "Choose a player or a team", [Translation(ZH_CN, "选择玩家或团队")])
	RECIPIENT_HINT,

	@Variant("revoke_project", "Remove project and all participants", [Translation(ZH_CN, "撤销整个项目和所有参与关系")])
	REVOKE_PROJECT,

	@Variant("remove_player", "Remove one participant", [Translation(ZH_CN, "移除一名参与者")])
	REMOVE_PLAYER,
	;

	private val key = "$FORM_PREFIX.${name.lowercase()}"

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
