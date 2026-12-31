package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.enumKey

import net.minecraft.network.chat.Component

private const val DETAIL_PREFIX = "gtpm.tooltip.team.detail"

@TransPrefix(namePrefix = DETAIL_PREFIX)
internal enum class RecordLabel {
	@EnumEnUS("Team · %s")
	@EnumZhCN("团队 · %s")
	ORGANIZATION,

	@EnumEnUS("Admission · %s")
	@EnumZhCN("加入方式 · %s")
	ADMISSION,

	@EnumEnUS("Visibility · %s")
	@EnumZhCN("可见性 · %s")
	VISIBILITY,

	@EnumEnUS("Membership · %s")
	@EnumZhCN("成员身份 · %s")
	JOINED,

	@EnumEnUS("Leader · %s")
	@EnumZhCN("队长 · %s")
	LEADER,

	@EnumEnUS("Source · %s")
	@EnumZhCN("来源 · %s")
	SOURCE,

	@EnumEnUS("Department · %s")
	@EnumZhCN("部门 · %s")
	DEPARTMENT,

	@EnumEnUS("Position · %s")
	@EnumZhCN("岗位 · %s")
	POSITION,

	@EnumEnUS("Role · %s")
	@EnumZhCN("角色 · %s")
	ROLE,

	@EnumEnUS("Member")
	@EnumZhCN("成员")
	MEMBER,

	@EnumEnUS("Online")
	@EnumZhCN("在线")
	ONLINE,

	@EnumEnUS("Offline")
	@EnumZhCN("离线")
	OFFLINE,

	@EnumEnUS("Invitations")
	@EnumZhCN("邀请与申请")
	INVITES,

	@EnumEnUS("Machine permissions")
	@EnumZhCN("机器权限")
	RIGHTS,

	@EnumEnUS("Scope · %s")
	@EnumZhCN("范围 · %s")
	SCOPE,

	@EnumEnUS("Reviewer · %s")
	@EnumZhCN("审核人 · %s")
	REVIEWER,

	@EnumEnUS("Votes · %s / %s")
	@EnumZhCN("已投票 · %s / %s")
	VOTES,

	@EnumEnUS("Execution · %s")
	@EnumZhCN("执行状态 · %s")
	EXECUTION,

	@EnumEnUS("Submitted · %s")
	@EnumZhCN("提交时间 · %s")
	CREATED,

	@EnumEnUS("Expires · %s")
	@EnumZhCN("到期时间 · %s")
	UNTIL,

	@EnumEnUS("Affected machines · %s")
	@EnumZhCN("涉及设备 · %s 台")
	INCLUDED,

	@EnumEnUS("Recipient · %s")
	@EnumZhCN("接收方 · %s")
	RECIPIENT,

	@EnumEnUS("Location · %s")
	@EnumZhCN("位置 · %s")
	LOCATION,

	@EnumEnUS("Archive plan · %s")
	@EnumZhCN("归档计划 · %s")
	PLAN,

	@EnumEnUS("Configured port rules · %s")
	@EnumZhCN("已配置端口规则 · %s 条")
	PORT_COUNT,

	@EnumEnUS("Unassigned")
	@EnumZhCN("未分配")
	UNASSIGNED,

	@EnumEnUS("Pending · %s")
	@EnumZhCN("待审批 · %s")
	PENDING,

	@EnumEnUS("Awaiting acceptance")
	@EnumZhCN("待接收")
	RECEIVE,

	@EnumEnUS("This request is out of date.")
	@EnumZhCN("该申请依据的版本已过期。")
	URGENT,

	@EnumEnUS("Needs a separate reviewer")
	@EnumZhCN("需其他审批人处理")
	DEFERRED,

	@EnumEnUS("Joined · %s")
	@EnumZhCN("入队时间 · %s")
	SINCE,

	@EnumEnUS("Invited by %s")
	@EnumZhCN("邀请人 · %s")
	BY,

	@EnumEnUS("Already in a primary team. Resolve that membership first.")
	@EnumZhCN("已有主职，需先处理原主职关系。")
	CONFLICT,

	@EnumEnUS("%s online · %s members")
	@EnumZhCN("在线 %s · 在队 %s")
	SUMMARY,

	@EnumEnUS("%s registered machines")
	@EnumZhCN("登记设备 %s 台")
	MACHINES,

	@EnumEnUS("Last verified · %s")
	@EnumZhCN("上次核验 · %s")
	LAST_SYNC,

	@EnumEnUS("Verification suspended. Showing the last confirmed roster.")
	@EnumZhCN("核验已暂停，显示上次确认的名册。")
	PAUSED,

	@EnumEnUS("Independent membership")
	@EnumZhCN("独立加入")
	INDEPENDENT,

	@EnumEnUS("Effective")
	@EnumZhCN("已生效")
	EFFECTIVE,

	@EnumEnUS("Parent team")
	@EnumZhCN("母团队")
	PARENT,

	@EnumEnUS("Child team")
	@EnumZhCN("下属团队")
	CHILD,

	@EnumEnUS("Pending application")
	@EnumZhCN("等待接纳")
	APPLICATION,

	@EnumEnUS("Participants · %s")
	@EnumZhCN("项目成员 · %s")
	PARTICIPANTS,

	@EnumEnUS("Effective policy · %s")
	@EnumZhCN("生效规则 · %s")
	RULE,

	@EnumEnUS("Policy set by %s")
	@EnumZhCN("规则来自 · %s")
	POLICY_SOURCE,

	@EnumEnUS("External leader · %s")
	@EnumZhCN("外部队长 · %s")
	EXTERNAL_LEADER,

	@EnumEnUS("Primary membership required for leadership")
	@EnumZhCN("接任队长需本队主职")
	STALE_ROLE,

	@EnumEnUS("Reviewer")
	@EnumZhCN("审批人")
	REVIEWER_ROLE,

	@EnumEnUS("Approved by %s")
	@EnumZhCN("赞成票 · %s")
	VOTED,

	@EnumEnUS("Original request · %s")
	@EnumZhCN("原始申请 · %s")
	RAW,

	@EnumEnUS("Target · %s")
	@EnumZhCN("涉及对象 · %s")
	TARGET,

	@EnumEnUS("Impact")
	@EnumZhCN("执行影响")
	IMPACT,

	@EnumEnUS("Submitted")
	@EnumZhCN("已提交")
	SUBMITTED,

	@EnumEnUS("Waiting for approval")
	@EnumZhCN("等待审核")
	WAITING,

	@EnumEnUS("%s · %s machines")
	@EnumZhCN("%s · %s 台")
	ARCHIVE_COUNT,

	@EnumEnUS("Department")
	@EnumZhCN("部门")
	DEPARTMENT_ENTRY,

	@EnumEnUS("Position")
	@EnumZhCN("岗位")
	POSITION_ENTRY,

	@EnumEnUS("Assignment")
	@EnumZhCN("任职")
	ASSIGNMENT_ENTRY,

	@EnumEnUS("Project")
	@EnumZhCN("项目")
	PROJECT_ENTRY,

	@EnumEnUS("Created · %s")
	@EnumZhCN("成立时间 · %s")
	CREATED_AT,

	@EnumEnUS("No provider installed")
	@EnumZhCN("尚未接入外部提供者")
	NO_PROVIDER,

	@EnumEnUS("System")
	@EnumZhCN("系统")
	SYSTEM,

	@EnumEnUS("Register machine")
	@EnumZhCN("登记设备")
	REGISTER,

	@EnumEnUS("Remove machine")
	@EnumZhCN("注销设备")
	REMOVE_ASSET,

	@EnumEnUS("Receive machine")
	@EnumZhCN("接收设备")
	ACCEPT_ASSET,

	@EnumEnUS("Transfer machine")
	@EnumZhCN("转让设备")
	TRANSFER_ASSET,

	@EnumEnUS("Apply to join")
	@EnumZhCN("申请入队")
	APPLY,

	@EnumEnUS("Join team")
	@EnumZhCN("加入团队")
	JOIN,

	@EnumEnUS("Research complete")
	@EnumZhCN("科研完成")
	COMPLETE,

	@EnumEnUS("Check roster")
	@EnumZhCN("核对外部名册")
	RECONCILE,

	@EnumEnUS("Execute request")
	@EnumZhCN("执行申请")
	PROCESS,

	@EnumEnUS("Request expired")
	@EnumZhCN("申请过期")
	EXPIRE,

	@EnumEnUS("Submit request")
	@EnumZhCN("提交申请")
	REQUEST,

	@EnumEnUS("Transfer to %s")
	@EnumZhCN("移交给 %s")
	HANDOVER,

	@EnumEnUS("Too few eligible reviewers to reach the required vote count.")
	@EnumZhCN("可投票的审批人数不足，无法达到通过票数。")
	REVIEW_NEEDED,

	@EnumEnUS("Machine · %s")
	@EnumZhCN("指定设备 · %s")
	MACHINE_SCOPE,

	@EnumEnUS("Entire team")
	@EnumZhCN("整个团队")
	ALL_SCOPE,

	@EnumEnUS("%s gets %s")
	@EnumZhCN("授予 %s %s权限")
	GRANT_TO,

	@EnumEnUS("%s · %s · %s · %s")
	@EnumZhCN("%s · %s · %s · %s")
	PORT,
	;

	private val key = enumKey(DETAIL_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
