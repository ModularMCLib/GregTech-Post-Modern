package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.enumKey

import net.minecraft.network.chat.Component

private const val FORM_PREFIX = "gtpm.tooltip.team.form"

@TransPrefix(namePrefix = FORM_PREFIX)
internal enum class FormLabel {
	@EnumEnUS("Name")
	@EnumZhCN("名称")
	NAME,

	@EnumEnUS("Tag")
	@EnumZhCN("简称")
	TAG,

	@EnumEnUS("Description")
	@EnumZhCN("简介")
	DESCRIPTION,

	@EnumEnUS("Admission")
	@EnumZhCN("加入方式")
	ADMISSION,

	@EnumEnUS("Visibility")
	@EnumZhCN("可见性")
	VISIBILITY,

	@EnumEnUS("Player")
	@EnumZhCN("玩家")
	PLAYER,

	@EnumEnUS("Membership")
	@EnumZhCN("主职或兼职")
	MEMBERSHIP,

	@EnumEnUS("Decision")
	@EnumZhCN("决定")
	DECISION,

	@EnumEnUS("Add")
	@EnumZhCN("添加")
	ADD,

	@EnumEnUS("Remove")
	@EnumZhCN("移除")
	REMOVE,

	@EnumEnUS("Votes needed")
	@EnumZhCN("所需票数")
	QUORUM,

	@EnumEnUS("Parent")
	@EnumZhCN("上级部门")
	PARENT,

	@EnumEnUS("Department")
	@EnumZhCN("部门")
	DEPARTMENT,

	@EnumEnUS("Position")
	@EnumZhCN("岗位")
	POSITION,

	@EnumEnUS("Project")
	@EnumZhCN("项目")
	PROJECT,

	@EnumEnUS("Role ID")
	@EnumZhCN("角色键")
	ROLE,

	@EnumEnUS("Permission")
	@EnumZhCN("权限")
	PERMISSION,

	@EnumEnUS("Permissions")
	@EnumZhCN("权限列表")
	PERMISSIONS,

	@EnumEnUS("Scope")
	@EnumZhCN("范围")
	SCOPE,

	@EnumEnUS("Expires (ms)")
	@EnumZhCN("到期时间戳")
	UNTIL,

	@EnumEnUS("Use machines")
	@EnumZhCN("使用机器")
	USE,

	@EnumEnUS("Dismantle")
	@EnumZhCN("拆除机器")
	BREAK,

	@EnumEnUS("Category")
	@EnumZhCN("分类")
	CATEGORY,

	@EnumEnUS("Side")
	@EnumZhCN("端口面")
	SIDE,

	@EnumEnUS("Any side")
	@EnumZhCN("任意面")
	ANY,

	@EnumEnUS("Unsided")
	@EnumZhCN("无方向")
	UNSIDED,

	@EnumEnUS("Medium")
	@EnumZhCN("介质")
	MEDIUM,

	@EnumEnUS("Items")
	@EnumZhCN("物品")
	ITEM,

	@EnumEnUS("Fluids")
	@EnumZhCN("流体")
	FLUID,

	@EnumEnUS("Energy")
	@EnumZhCN("能量")
	ENERGY,

	@EnumEnUS("Laser")
	@EnumZhCN("激光")
	LASER,

	@EnumEnUS("Flow")
	@EnumZhCN("流向")
	FLOW,

	@EnumEnUS("Input")
	@EnumZhCN("输入")
	IN,

	@EnumEnUS("Output")
	@EnumZhCN("输出")
	OUT,

	@EnumEnUS("Rule")
	@EnumZhCN("规则")
	RULE,

	@EnumEnUS("Inherit")
	@EnumZhCN("继承")
	INHERIT,

	@EnumEnUS("Restore")
	@EnumZhCN("恢复")
	RESTORE,

	@EnumEnUS("Recipient")
	@EnumZhCN("接收方")
	TARGET,

	@EnumEnUS("Team")
	@EnumZhCN("团队")
	TEAM,

	@EnumEnUS("Alliance ID")
	@EnumZhCN("联盟键")
	ALLIANCE,

	@EnumEnUS("Provider")
	@EnumZhCN("提供者")
	PROVIDER,

	@EnumEnUS("External ID")
	@EnumZhCN("外部团队 ID")
	EXTERNAL,

	@EnumEnUS("Operation")
	@EnumZhCN("业务操作")
	OPERATION,

	@EnumEnUS("Arguments")
	@EnumZhCN("参数")
	ARGUMENTS,

	@EnumEnUS("Optional")
	@EnumZhCN("选填")
	OPTIONAL,

	@EnumEnUS("Check the field marked in red.")
	@EnumZhCN("请检查标红的字段。")
	REQUIRED,

	@EnumEnUS("Review")
	@EnumZhCN("核对操作")
	NEXT,

	@EnumEnUS("Takes effect directly")
	@EnumZhCN("直接执行")
	DIRECT,

	@EnumEnUS("Requires approval by another reviewer")
	@EnumZhCN("需其他审批人通过后执行")
	REVIEW,

	@EnumEnUS("Everyone can use, configure and dismantle this machine. Inventory and channel access stay restricted.")
	@EnumZhCN("公开后任何人均可操作、配置和拆除机器，库存与频道权限不变。")
	PUBLIC_WARNING,

	@EnumEnUS("Ownership changes only when the recipient accepts.")
	@EnumZhCN("接收方确认后才会变更归属。")
	OFFER_WARNING,

	@EnumEnUS("Memberships end. Unplanned private machines are frozen and public machines stay public.")
	@EnumZhCN("归档将结束成员关系。未指定计划的私有机器冻结，已公开的机器保持公开。")
	ARCHIVE_WARNING,

	@EnumEnUS("This will remove the project and its participant list.")
	@EnumZhCN("确认后将撤销整个项目及其参与关系。")
	PROJECT_WARNING,

	@EnumEnUS("A new primary team becomes your work identity. Existing machines keep their owner.")
	@EnumZhCN("获得主职后工作身份将切到该队，已有机器归属不变。")
	PRIMARY_WARNING,

	@EnumEnUS("Members relying on this binding will lose their team access.")
	@EnumZhCN("仅通过此绑定加入的成员将失去团队权限。")
	UNBIND_WARNING,

	@EnumEnUS("* for all, or pick one machine")
	@EnumZhCN("* 为全部，或选择设备")
	SCOPE_HINT,

	@EnumEnUS("Use * for all quests, ftb/<decimal ID> or heracles/<ID>")
	@EnumZhCN("* 为全部任务，也可填 ftb/<十进制编号> 或 heracles/<任务 ID>")
	QUEST_SCOPE_HINT,

	@EnumEnUS("0 for permanent, or Unix milliseconds")
	@EnumZhCN("0 为永久，或输入毫秒时间戳")
	TIME_HINT,

	@EnumEnUS("Copy ID")
	@EnumZhCN("复制 ID")
	COPY,

	@EnumEnUS("ID copied")
	@EnumZhCN("已复制 ID")
	COPIED,

	@EnumEnUS("Choose online or enter a UUID")
	@EnumZhCN("选择在线玩家或输入 UUID")
	CHOOSE_PLAYER,

	@EnumEnUS("Choose or enter a permission ID")
	@EnumZhCN("选择或输入权限键")
	CHOOSE_PERMISSION,

	@EnumEnUS("Keep tracking")
	@EnumZhCN("持续跟踪")
	TRACK,

	@EnumEnUS("Requires acceptance")
	@EnumZhCN("等待对方确认")
	WAITING,

	@EnumEnUS("Cast a vote for this request")
	@EnumZhCN("对本次申请投票")
	REVIEW_VOTE,

	@EnumEnUS("Duration")
	@EnumZhCN("有效期")
	PERIOD,

	@EnumEnUS("1 hour")
	@EnumZhCN("1 小时")
	TIME_1H,

	@EnumEnUS("2 hours")
	@EnumZhCN("2 小时")
	TIME_2H,

	@EnumEnUS("1 day")
	@EnumZhCN("1 天")
	TIME_1D,

	@EnumEnUS("7 days")
	@EnumZhCN("7 天")
	TIME_7D,

	@EnumEnUS("Choose a player or a team")
	@EnumZhCN("选择玩家或团队")
	RECIPIENT_HINT,

	@EnumEnUS("Remove project and all participants")
	@EnumZhCN("撤销整个项目和所有参与关系")
	REVOKE_PROJECT,

	@EnumEnUS("Remove one participant")
	@EnumZhCN("移除一名参与者")
	REMOVE_PLAYER,
	;

	private val key = enumKey(FORM_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
