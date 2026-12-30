package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.data.lang.EnumText
import com.modularmc.gtpm.data.lang.enumKey

import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component

private const val DETAIL_PREFIX = "gtpm.tooltip.team.detail"

@TransPrefix(namePrefix = DETAIL_PREFIX)
internal enum class RecordLabel {
	@EnumText("Team · %s", "团队 · %s")
	ORGANIZATION,

	@EnumText("Admission · %s", "加入方式 · %s")
	ADMISSION,

	@EnumText("Visibility · %s", "可见性 · %s")
	VISIBILITY,

	@EnumText("Membership · %s", "成员身份 · %s")
	JOINED,

	@EnumText("Leader · %s", "队长 · %s")
	LEADER,

	@EnumText("Source · %s", "来源 · %s")
	SOURCE,

	@EnumText("Department · %s", "部门 · %s")
	DEPARTMENT,

	@EnumText("Position · %s", "岗位 · %s")
	POSITION,

	@EnumText("Role · %s", "角色 · %s")
	ROLE,

	@EnumText("Member", "成员")
	MEMBER,

	@EnumText("Online", "在线")
	ONLINE,

	@EnumText("Offline", "离线")
	OFFLINE,

	@EnumText("Invitations", "邀请与申请")
	INVITES,

	@EnumText("Machine permissions", "机器权限")
	RIGHTS,

	@EnumText("Scope · %s", "范围 · %s")
	SCOPE,

	@EnumText("Reviewer · %s", "审核人 · %s")
	REVIEWER,

	@EnumText("Votes · %s / %s", "已投票 · %s / %s")
	VOTES,

	@EnumText("Execution · %s", "执行状态 · %s")
	EXECUTION,

	@EnumText("Submitted · %s", "提交时间 · %s")
	CREATED,

	@EnumText("Expires · %s", "到期时间 · %s")
	UNTIL,

	@EnumText("Affected machines · %s", "涉及设备 · %s 台")
	INCLUDED,

	@EnumText("Recipient · %s", "接收方 · %s")
	RECIPIENT,

	@EnumText("Location · %s", "位置 · %s")
	LOCATION,

	@EnumText("Archive plan · %s", "归档计划 · %s")
	PLAN,

	@EnumText("Configured port rules · %s", "已配置端口规则 · %s 条")
	PORT_COUNT,

	@EnumText("Unassigned", "未分配")
	UNASSIGNED,

	@EnumText("Pending · %s", "待审批 · %s")
	PENDING,

	@EnumText("Awaiting acceptance", "待接收")
	RECEIVE,

	@EnumText("This request is out of date.", "该申请依据的版本已过期。")
	URGENT,

	@EnumText("Needs a separate reviewer", "需其他审批人处理")
	DEFERRED,

	@EnumText("Joined · %s", "入队时间 · %s")
	SINCE,

	@EnumText("Invited by %s", "邀请人 · %s")
	BY,

	@EnumText("Already in a primary team. Resolve that membership first.", "已有主职，需先处理原主职关系。")
	CONFLICT,

	@EnumText("%s online · %s members", "在线 %s · 在队 %s")
	SUMMARY,

	@EnumText("%s registered machines", "登记设备 %s 台")
	MACHINES,

	@EnumText("Last verified · %s", "上次核验 · %s")
	LAST_SYNC,

	@EnumText("Verification suspended. Showing the last confirmed roster.", "核验已暂停，显示上次确认的名册。")
	PAUSED,

	@EnumText("Independent membership", "独立加入")
	INDEPENDENT,

	@EnumText("Effective", "已生效")
	EFFECTIVE,

	@EnumText("Parent team", "母团队")
	PARENT,

	@EnumText("Child team", "下属团队")
	CHILD,

	@EnumText("Pending application", "等待接纳")
	APPLICATION,

	@EnumText("Participants · %s", "项目成员 · %s")
	PARTICIPANTS,

	@EnumText("Effective policy · %s", "生效规则 · %s")
	RULE,

	@EnumText("Policy set by %s", "规则来自 · %s")
	POLICY_SOURCE,

	@EnumText("External leader · %s", "外部队长 · %s")
	EXTERNAL_LEADER,

	@EnumText("Primary membership required for leadership", "接任队长需本队主职")
	STALE_ROLE,

	@EnumText("Reviewer", "审批人")
	REVIEWER_ROLE,

	@EnumText("Approved by %s", "赞成票 · %s")
	VOTED,

	@EnumText("Original request · %s", "原始申请 · %s")
	RAW,

	@EnumText("Target · %s", "涉及对象 · %s")
	TARGET,

	@EnumText("Impact", "执行影响")
	IMPACT,

	@EnumText("Submitted", "已提交")
	SUBMITTED,

	@EnumText("Waiting for approval", "等待审核")
	WAITING,

	@EnumText("%s · %s machines", "%s · %s 台")
	ARCHIVE_COUNT,

	@EnumText("Department", "部门")
	DEPARTMENT_ENTRY,

	@EnumText("Position", "岗位")
	POSITION_ENTRY,

	@EnumText("Assignment", "任职")
	ASSIGNMENT_ENTRY,

	@EnumText("Project", "项目")
	PROJECT_ENTRY,

	@EnumText("Created · %s", "成立时间 · %s")
	CREATED_AT,

	@EnumText("No provider installed", "尚未接入外部提供者")
	NO_PROVIDER,

	@EnumText("System", "系统")
	SYSTEM,

	@EnumText("Register machine", "登记设备")
	REGISTER,

	@EnumText("Remove machine", "注销设备")
	REMOVE_ASSET,

	@EnumText("Receive machine", "接收设备")
	ACCEPT_ASSET,

	@EnumText("Transfer machine", "转让设备")
	TRANSFER_ASSET,

	@EnumText("Apply to join", "申请入队")
	APPLY,

	@EnumText("Join team", "加入团队")
	JOIN,

	@EnumText("Research complete", "科研完成")
	COMPLETE,

	@EnumText("Check roster", "核对外部名册")
	RECONCILE,

	@EnumText("Execute request", "执行申请")
	PROCESS,

	@EnumText("Request expired", "申请过期")
	EXPIRE,

	@EnumText("Submit request", "提交申请")
	REQUEST,

	@EnumText("Transfer to %s", "移交给 %s")
	HANDOVER,

	@EnumText("Too few eligible reviewers to reach the required vote count.", "可投票的审批人数不足，无法达到通过票数。")
	REVIEW_NEEDED,

	@EnumText("Machine · %s", "指定设备 · %s")
	MACHINE_SCOPE,

	@EnumText("Entire team", "整个团队")
	ALL_SCOPE,

	@EnumText("%s gets %s", "授予 %s %s权限")
	GRANT_TO,

	@EnumText("%s · %s · %s · %s", "%s · %s · %s · %s")
	PORT,
	;

	private val key = enumKey(DETAIL_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
