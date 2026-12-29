package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.data.lang.EnumText
import com.modularmc.gtpm.data.lang.enumKey

import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component

private const val FORM_PREFIX = "gtpm.tooltip.team.form"

@TransPrefix(namePrefix = FORM_PREFIX)
internal enum class FormLabel {
	@EnumText("Name", "名称")
	NAME,

	@EnumText("Tag", "简称")
	TAG,

	@EnumText("Description", "简介")
	DESCRIPTION,

	@EnumText("Admission", "加入方式")
	ADMISSION,

	@EnumText("Visibility", "可见性")
	VISIBILITY,

	@EnumText("Player", "玩家")
	PLAYER,

	@EnumText("Membership", "主职或兼职")
	MEMBERSHIP,

	@EnumText("Decision", "决定")
	DECISION,

	@EnumText("Add", "添加")
	ADD,

	@EnumText("Remove", "移除")
	REMOVE,

	@EnumText("Votes needed", "所需票数")
	QUORUM,

	@EnumText("Parent", "上级部门")
	PARENT,

	@EnumText("Department", "部门")
	DEPARTMENT,

	@EnumText("Position", "岗位")
	POSITION,

	@EnumText("Project", "项目")
	PROJECT,

	@EnumText("Role ID", "角色键")
	ROLE,

	@EnumText("Permission", "权限")
	PERMISSION,

	@EnumText("Permissions", "权限列表")
	PERMISSIONS,

	@EnumText("Scope", "范围")
	SCOPE,

	@EnumText("Expires (ms)", "到期时间戳")
	UNTIL,

	@EnumText("Use machines", "使用机器")
	USE,

	@EnumText("Dismantle", "拆除机器")
	BREAK,

	@EnumText("Category", "分类")
	CATEGORY,

	@EnumText("Side", "端口面")
	SIDE,

	@EnumText("Any side", "任意面")
	ANY,

	@EnumText("Unsided", "无方向")
	UNSIDED,

	@EnumText("Medium", "介质")
	MEDIUM,

	@EnumText("Items", "物品")
	ITEM,

	@EnumText("Fluids", "流体")
	FLUID,

	@EnumText("Energy", "能量")
	ENERGY,

	@EnumText("Laser", "激光")
	LASER,

	@EnumText("Flow", "流向")
	FLOW,

	@EnumText("Input", "输入")
	IN,

	@EnumText("Output", "输出")
	OUT,

	@EnumText("Rule", "规则")
	RULE,

	@EnumText("Inherit", "继承")
	INHERIT,

	@EnumText("Restore", "恢复")
	RESTORE,

	@EnumText("Recipient", "接收方")
	TARGET,

	@EnumText("Team", "团队")
	TEAM,

	@EnumText("Alliance ID", "联盟键")
	ALLIANCE,

	@EnumText("Provider", "提供者")
	PROVIDER,

	@EnumText("External ID", "外部团队 ID")
	EXTERNAL,

	@EnumText("Operation", "业务操作")
	OPERATION,

	@EnumText("Arguments", "参数")
	ARGUMENTS,

	@EnumText("Optional", "选填")
	OPTIONAL,

	@EnumText("Check the field marked in red.", "请检查标红的字段。")
	REQUIRED,

	@EnumText("Review", "核对操作")
	NEXT,

	@EnumText("Takes effect directly", "直接执行")
	DIRECT,

	@EnumText("Requires approval by another reviewer", "需其他审批人通过后执行")
	REVIEW,

	@EnumText("Everyone can use, configure and dismantle this machine. Inventory and channel access stay restricted.", "公开后任何人均可操作、配置和拆除机器，库存与频道权限不变。")
	PUBLIC_WARNING,

	@EnumText("Ownership changes only when the recipient accepts.", "接收方确认后才会变更归属。")
	OFFER_WARNING,

	@EnumText("Memberships end. Unplanned private machines are frozen and public machines stay public.", "归档将结束成员关系。未指定计划的私有机器冻结，已公开的机器保持公开。")
	ARCHIVE_WARNING,

	@EnumText("This will remove the project and its participant list.", "确认后将撤销整个项目及其参与关系。")
	PROJECT_WARNING,

	@EnumText("A new primary team becomes your work identity. Existing machines keep their owner.", "获得主职后工作身份将切到该队，已有机器归属不变。")
	PRIMARY_WARNING,

	@EnumText("Members relying on this binding will lose their team access.", "仅通过此绑定加入的成员将失去团队权限。")
	UNBIND_WARNING,

	@EnumText("* for all, or pick one machine", "* 为全部，或选择设备")
	SCOPE_HINT,

	@EnumText("Use * for all quests, ftb/<decimal ID> or heracles/<ID>", "* 为全部任务，也可填 ftb/<十进制编号> 或 heracles/<任务 ID>")
	QUEST_SCOPE_HINT,

	@EnumText("0 for permanent, or Unix milliseconds", "0 为永久，或输入毫秒时间戳")
	TIME_HINT,

	@EnumText("Copy ID", "复制 ID")
	COPY,

	@EnumText("ID copied", "已复制 ID")
	COPIED,

	@EnumText("Choose online or enter a UUID", "选择在线玩家或输入 UUID")
	CHOOSE_PLAYER,

	@EnumText("Choose or enter a permission ID", "选择或输入权限键")
	CHOOSE_PERMISSION,

	@EnumText("Keep tracking", "持续跟踪")
	TRACK,

	@EnumText("Requires acceptance", "等待对方确认")
	WAITING,

	@EnumText("Cast a vote for this request", "对本次申请投票")
	REVIEW_VOTE,

	@EnumText("Duration", "有效期")
	PERIOD,

	@EnumText("1 hour", "1 小时")
	TIME_1H,

	@EnumText("2 hours", "2 小时")
	TIME_2H,

	@EnumText("1 day", "1 天")
	TIME_1D,

	@EnumText("7 days", "7 天")
	TIME_7D,

	@EnumText("Choose a player or a team", "选择玩家或团队")
	RECIPIENT_HINT,

	@EnumText("Remove project and all participants", "撤销整个项目和所有参与关系")
	REVOKE_PROJECT,

	@EnumText("Remove one participant", "移除一名参与者")
	REMOVE_PLAYER,
	;

	private val key = enumKey(FORM_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
