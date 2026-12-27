package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val FORM_PREFIX = "gtpm.tooltip.team.form"

@TransPrefix(namePrefix = FORM_PREFIX)
internal enum class FormLabel {
	@Trans(source = "Name", translations = [Translation(ZH_CN, "名称")])
	NAME,

	@Trans(source = "Tag", translations = [Translation(ZH_CN, "简称")])
	TAG,

	@Trans(source = "Description", translations = [Translation(ZH_CN, "简介")])
	DESCRIPTION,

	@Trans(source = "Admission", translations = [Translation(ZH_CN, "加入方式")])
	ADMISSION,

	@Trans(source = "Visibility", translations = [Translation(ZH_CN, "可见性")])
	VISIBILITY,

	@Trans(source = "Player", translations = [Translation(ZH_CN, "玩家")])
	PLAYER,

	@Trans(source = "Membership", translations = [Translation(ZH_CN, "主职或兼职")])
	MEMBERSHIP,

	@Trans(source = "Decision", translations = [Translation(ZH_CN, "决定")])
	DECISION,

	@Trans(source = "Add", translations = [Translation(ZH_CN, "添加")])
	ADD,

	@Trans(source = "Remove", translations = [Translation(ZH_CN, "移除")])
	REMOVE,

	@Trans(source = "Votes needed", translations = [Translation(ZH_CN, "所需票数")])
	QUORUM,

	@Trans(source = "Parent", translations = [Translation(ZH_CN, "上级部门")])
	PARENT,

	@Trans(source = "Department", translations = [Translation(ZH_CN, "部门")])
	DEPARTMENT,

	@Trans(source = "Position", translations = [Translation(ZH_CN, "岗位")])
	POSITION,

	@Trans(source = "Project", translations = [Translation(ZH_CN, "项目")])
	PROJECT,

	@Trans(source = "Role ID", translations = [Translation(ZH_CN, "角色键")])
	ROLE,

	@Trans(source = "Permission", translations = [Translation(ZH_CN, "权限")])
	PERMISSION,

	@Trans(source = "Permissions", translations = [Translation(ZH_CN, "权限列表")])
	PERMISSIONS,

	@Trans(source = "Scope", translations = [Translation(ZH_CN, "范围")])
	SCOPE,

	@Trans(source = "Expires (ms)", translations = [Translation(ZH_CN, "到期时间戳")])
	UNTIL,

	@Trans(source = "Use machines", translations = [Translation(ZH_CN, "使用机器")])
	USE,

	@Trans(source = "Dismantle", translations = [Translation(ZH_CN, "拆除机器")])
	BREAK,

	@Trans(source = "Category", translations = [Translation(ZH_CN, "分类")])
	CATEGORY,

	@Trans(source = "Side", translations = [Translation(ZH_CN, "端口面")])
	SIDE,

	@Trans(source = "Any side", translations = [Translation(ZH_CN, "任意面")])
	ANY,

	@Trans(source = "Unsided", translations = [Translation(ZH_CN, "无方向")])
	UNSIDED,

	@Trans(source = "Medium", translations = [Translation(ZH_CN, "介质")])
	MEDIUM,

	@Trans(source = "Items", translations = [Translation(ZH_CN, "物品")])
	ITEM,

	@Trans(source = "Fluids", translations = [Translation(ZH_CN, "流体")])
	FLUID,

	@Trans(source = "Energy", translations = [Translation(ZH_CN, "能量")])
	ENERGY,

	@Trans(source = "Laser", translations = [Translation(ZH_CN, "激光")])
	LASER,

	@Trans(source = "Flow", translations = [Translation(ZH_CN, "流向")])
	FLOW,

	@Trans(source = "Input", translations = [Translation(ZH_CN, "输入")])
	IN,

	@Trans(source = "Output", translations = [Translation(ZH_CN, "输出")])
	OUT,

	@Trans(source = "Rule", translations = [Translation(ZH_CN, "规则")])
	RULE,

	@Trans(source = "Inherit", translations = [Translation(ZH_CN, "继承")])
	INHERIT,

	@Trans(source = "Restore", translations = [Translation(ZH_CN, "恢复")])
	RESTORE,

	@Trans(source = "Recipient", translations = [Translation(ZH_CN, "接收方")])
	TARGET,

	@Trans(source = "Team", translations = [Translation(ZH_CN, "团队")])
	TEAM,

	@Trans(source = "Alliance ID", translations = [Translation(ZH_CN, "联盟键")])
	ALLIANCE,

	@Trans(source = "Provider", translations = [Translation(ZH_CN, "提供者")])
	PROVIDER,

	@Trans(source = "External ID", translations = [Translation(ZH_CN, "外部团队 ID")])
	EXTERNAL,

	@Trans(source = "Operation", translations = [Translation(ZH_CN, "业务操作")])
	OPERATION,

	@Trans(source = "Arguments", translations = [Translation(ZH_CN, "参数")])
	ARGUMENTS,

	@Trans(source = "Optional", translations = [Translation(ZH_CN, "选填")])
	OPTIONAL,

	@Trans(source = "Check the field marked in red.", translations = [Translation(ZH_CN, "请检查标红的字段。")])
	REQUIRED,

	@Trans(source = "Review", translations = [Translation(ZH_CN, "核对操作")])
	NEXT,

	@Trans(source = "Takes effect directly", translations = [Translation(ZH_CN, "直接执行")])
	DIRECT,

	@Trans(source = "Requires approval by another reviewer", translations = [Translation(ZH_CN, "需其他审批人通过后执行")])
	REVIEW,

	@Trans(source = "Everyone can use, configure and dismantle this machine. Inventory and channel access stay restricted.", translations = [Translation(ZH_CN, "公开后任何人均可操作、配置和拆除机器，库存与频道权限不变。")])
	PUBLIC_WARNING,

	@Trans(source = "Ownership changes only when the recipient accepts.", translations = [Translation(ZH_CN, "接收方确认后才会变更归属。")])
	OFFER_WARNING,

	@Trans(source = "Memberships end. Unplanned private machines are frozen and public machines stay public.", translations = [Translation(ZH_CN, "归档将结束成员关系。未指定计划的私有机器冻结，已公开的机器保持公开。")])
	ARCHIVE_WARNING,

	@Trans(source = "This will remove the project and its participant list.", translations = [Translation(ZH_CN, "确认后将撤销整个项目及其参与关系。")])
	PROJECT_WARNING,

	@Trans(source = "A new primary team becomes your work identity. Existing machines keep their owner.", translations = [Translation(ZH_CN, "获得主职后工作身份将切到该队，已有机器归属不变。")])
	PRIMARY_WARNING,

	@Trans(source = "Members relying on this binding will lose their team access.", translations = [Translation(ZH_CN, "仅通过此绑定加入的成员将失去团队权限。")])
	UNBIND_WARNING,

	@Trans(source = "* for all, or pick one machine", translations = [Translation(ZH_CN, "* 为全部，或选择设备")])
	SCOPE_HINT,

	@Trans(source = "0 for permanent, or Unix milliseconds", translations = [Translation(ZH_CN, "0 为永久，或输入毫秒时间戳")])
	TIME_HINT,

	@Trans(source = "Copy ID", translations = [Translation(ZH_CN, "复制 ID")])
	COPY,

	@Trans(source = "ID copied", translations = [Translation(ZH_CN, "已复制 ID")])
	COPIED,

	@Trans(source = "Choose online or enter a UUID", translations = [Translation(ZH_CN, "选择在线玩家或输入 UUID")])
	CHOOSE_PLAYER,

	@Trans(source = "Choose or enter a permission ID", translations = [Translation(ZH_CN, "选择或输入权限键")])
	CHOOSE_PERMISSION,

	@Trans(source = "Keep tracking", translations = [Translation(ZH_CN, "持续跟踪")])
	TRACK,

	@Trans(source = "Requires acceptance", translations = [Translation(ZH_CN, "等待对方确认")])
	WAITING,

	@Trans(source = "Cast a vote for this request", translations = [Translation(ZH_CN, "对本次申请投票")])
	REVIEW_VOTE,

	@Trans(source = "Duration", translations = [Translation(ZH_CN, "有效期")])
	PERIOD,

	@Trans(source = "1 hour", translations = [Translation(ZH_CN, "1 小时")])
	TIME_1H,

	@Trans(source = "2 hours", translations = [Translation(ZH_CN, "2 小时")])
	TIME_2H,

	@Trans(source = "1 day", translations = [Translation(ZH_CN, "1 天")])
	TIME_1D,

	@Trans(source = "7 days", translations = [Translation(ZH_CN, "7 天")])
	TIME_7D,

	@Trans(source = "Choose a player or a team", translations = [Translation(ZH_CN, "选择玩家或团队")])
	RECIPIENT_HINT,

	@Trans(source = "Remove project and all participants", translations = [Translation(ZH_CN, "撤销整个项目和所有参与关系")])
	REVOKE_PROJECT,

	@Trans(source = "Remove one participant", translations = [Translation(ZH_CN, "移除一名参与者")])
	REMOVE_PLAYER,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$FORM_PREFIX.$name", *arguments)
}
