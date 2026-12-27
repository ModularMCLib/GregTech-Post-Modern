package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val DETAIL_PREFIX = "gtpm.tooltip.team.detail"

@TransPrefix(namePrefix = DETAIL_PREFIX)
internal enum class RecordLabel {
	@Trans(source = "Team · %s", translations = [Translation(ZH_CN, "团队 · %s")])
	ORGANIZATION,

	@Trans(source = "Admission · %s", translations = [Translation(ZH_CN, "加入方式 · %s")])
	ADMISSION,

	@Trans(source = "Visibility · %s", translations = [Translation(ZH_CN, "可见性 · %s")])
	VISIBILITY,

	@Trans(source = "Membership · %s", translations = [Translation(ZH_CN, "成员身份 · %s")])
	JOINED,

	@Trans(source = "Leader · %s", translations = [Translation(ZH_CN, "队长 · %s")])
	LEADER,

	@Trans(source = "Source · %s", translations = [Translation(ZH_CN, "来源 · %s")])
	SOURCE,

	@Trans(source = "Department · %s", translations = [Translation(ZH_CN, "部门 · %s")])
	DEPARTMENT,

	@Trans(source = "Position · %s", translations = [Translation(ZH_CN, "岗位 · %s")])
	POSITION,

	@Trans(source = "Role · %s", translations = [Translation(ZH_CN, "角色 · %s")])
	ROLE,

	@Trans(source = "Member", translations = [Translation(ZH_CN, "成员")])
	MEMBER,

	@Trans(source = "Online", translations = [Translation(ZH_CN, "在线")])
	ONLINE,

	@Trans(source = "Offline", translations = [Translation(ZH_CN, "离线")])
	OFFLINE,

	@Trans(source = "Invitations", translations = [Translation(ZH_CN, "邀请与申请")])
	INVITES,

	@Trans(source = "Machine permissions", translations = [Translation(ZH_CN, "机器权限")])
	RIGHTS,

	@Trans(source = "Scope · %s", translations = [Translation(ZH_CN, "范围 · %s")])
	SCOPE,

	@Trans(source = "Reviewer · %s", translations = [Translation(ZH_CN, "审核人 · %s")])
	REVIEWER,

	@Trans(source = "Votes · %s / %s", translations = [Translation(ZH_CN, "已投票 · %s / %s")])
	VOTES,

	@Trans(source = "Execution · %s", translations = [Translation(ZH_CN, "执行状态 · %s")])
	EXECUTION,

	@Trans(source = "Submitted · %s", translations = [Translation(ZH_CN, "提交时间 · %s")])
	CREATED,

	@Trans(source = "Expires · %s", translations = [Translation(ZH_CN, "到期时间 · %s")])
	UNTIL,

	@Trans(source = "Affected machines · %s", translations = [Translation(ZH_CN, "涉及设备 · %s 台")])
	INCLUDED,

	@Trans(source = "Recipient · %s", translations = [Translation(ZH_CN, "接收方 · %s")])
	RECIPIENT,

	@Trans(source = "Location · %s", translations = [Translation(ZH_CN, "位置 · %s")])
	LOCATION,

	@Trans(source = "Archive plan · %s", translations = [Translation(ZH_CN, "归档计划 · %s")])
	PLAN,

	@Trans(source = "Configured port rules · %s", translations = [Translation(ZH_CN, "已配置端口规则 · %s 条")])
	PORT_COUNT,

	@Trans(source = "Unassigned", translations = [Translation(ZH_CN, "未分配")])
	UNASSIGNED,

	@Trans(source = "Pending · %s", translations = [Translation(ZH_CN, "待审批 · %s")])
	PENDING,

	@Trans(source = "Awaiting acceptance", translations = [Translation(ZH_CN, "待接收")])
	RECEIVE,

	@Trans(source = "This request is out of date.", translations = [Translation(ZH_CN, "该申请依据的版本已过期。")])
	URGENT,

	@Trans(source = "Needs a separate reviewer", translations = [Translation(ZH_CN, "需其他审批人处理")])
	DEFERRED,

	@Trans(source = "Joined · %s", translations = [Translation(ZH_CN, "入队时间 · %s")])
	SINCE,

	@Trans(source = "Invited by %s", translations = [Translation(ZH_CN, "邀请人 · %s")])
	BY,

	@Trans(source = "Already in a primary team. Resolve that membership first.", translations = [Translation(ZH_CN, "已有主职，需先处理原主职关系。")])
	CONFLICT,

	@Trans(source = "%s online · %s members", translations = [Translation(ZH_CN, "在线 %s · 在队 %s")])
	SUMMARY,

	@Trans(source = "%s registered machines", translations = [Translation(ZH_CN, "登记设备 %s 台")])
	MACHINES,

	@Trans(source = "Last verified · %s", translations = [Translation(ZH_CN, "上次核验 · %s")])
	LAST_SYNC,

	@Trans(source = "Verification suspended. Showing the last confirmed roster.", translations = [Translation(ZH_CN, "核验已暂停，显示上次确认的名册。")])
	PAUSED,

	@Trans(source = "Independent membership", translations = [Translation(ZH_CN, "独立加入")])
	INDEPENDENT,

	@Trans(source = "Effective", translations = [Translation(ZH_CN, "已生效")])
	EFFECTIVE,

	@Trans(source = "Parent team", translations = [Translation(ZH_CN, "母团队")])
	PARENT,

	@Trans(source = "Child team", translations = [Translation(ZH_CN, "下属团队")])
	CHILD,

	@Trans(source = "Pending application", translations = [Translation(ZH_CN, "等待接纳")])
	APPLICATION,

	@Trans(source = "Participants · %s", translations = [Translation(ZH_CN, "项目成员 · %s")])
	PARTICIPANTS,

	@Trans(source = "Effective policy · %s", translations = [Translation(ZH_CN, "生效规则 · %s")])
	RULE,

	@Trans(source = "Policy set by %s", translations = [Translation(ZH_CN, "规则来自 · %s")])
	POLICY_SOURCE,

	@Trans(source = "External leader · %s", translations = [Translation(ZH_CN, "外部队长 · %s")])
	EXTERNAL_LEADER,

	@Trans(source = "Primary membership required for leadership", translations = [Translation(ZH_CN, "接任队长需本队主职")])
	STALE_ROLE,

	@Trans(source = "Reviewer", translations = [Translation(ZH_CN, "审批人")])
	REVIEWER_ROLE,

	@Trans(source = "Approved by %s", translations = [Translation(ZH_CN, "赞成票 · %s")])
	VOTED,

	@Trans(source = "Original request · %s", translations = [Translation(ZH_CN, "原始申请 · %s")])
	RAW,

	@Trans(source = "Target · %s", translations = [Translation(ZH_CN, "涉及对象 · %s")])
	TARGET,

	@Trans(source = "Impact", translations = [Translation(ZH_CN, "执行影响")])
	IMPACT,

	@Trans(source = "Submitted", translations = [Translation(ZH_CN, "已提交")])
	SUBMITTED,

	@Trans(source = "Waiting for approval", translations = [Translation(ZH_CN, "等待审核")])
	WAITING,

	@Trans(source = "%s · %s machines", translations = [Translation(ZH_CN, "%s · %s 台")])
	ARCHIVE_COUNT,

	@Trans(source = "Department", translations = [Translation(ZH_CN, "部门")])
	DEPARTMENT_ENTRY,

	@Trans(source = "Position", translations = [Translation(ZH_CN, "岗位")])
	POSITION_ENTRY,

	@Trans(source = "Assignment", translations = [Translation(ZH_CN, "任职")])
	ASSIGNMENT_ENTRY,

	@Trans(source = "Project", translations = [Translation(ZH_CN, "项目")])
	PROJECT_ENTRY,

	@Trans(source = "Created · %s", translations = [Translation(ZH_CN, "成立时间 · %s")])
	CREATED_AT,

	@Trans(source = "No provider installed", translations = [Translation(ZH_CN, "尚未接入外部提供者")])
	NO_PROVIDER,

	@Trans(source = "System", translations = [Translation(ZH_CN, "系统")])
	SYSTEM,

	@Trans(source = "Register machine", translations = [Translation(ZH_CN, "登记设备")])
	REGISTER,

	@Trans(source = "Remove machine", translations = [Translation(ZH_CN, "注销设备")])
	REMOVE_ASSET,

	@Trans(source = "Receive machine", translations = [Translation(ZH_CN, "接收设备")])
	ACCEPT_ASSET,

	@Trans(source = "Transfer machine", translations = [Translation(ZH_CN, "转让设备")])
	TRANSFER_ASSET,

	@Trans(source = "Apply to join", translations = [Translation(ZH_CN, "申请入队")])
	APPLY,

	@Trans(source = "Join team", translations = [Translation(ZH_CN, "加入团队")])
	JOIN,

	@Trans(source = "Research complete", translations = [Translation(ZH_CN, "科研完成")])
	COMPLETE,

	@Trans(source = "Check roster", translations = [Translation(ZH_CN, "核对外部名册")])
	RECONCILE,

	@Trans(source = "Execute request", translations = [Translation(ZH_CN, "执行申请")])
	PROCESS,

	@Trans(source = "Request expired", translations = [Translation(ZH_CN, "申请过期")])
	EXPIRE,

	@Trans(source = "Submit request", translations = [Translation(ZH_CN, "提交申请")])
	REQUEST,

	@Trans(source = "Transfer to %s", translations = [Translation(ZH_CN, "移交给 %s")])
	HANDOVER,

	@Trans(source = "Too few eligible reviewers to reach the required vote count.", translations = [Translation(ZH_CN, "可投票的审批人数不足，无法达到通过票数。")])
	REVIEW_NEEDED,

	@Trans(source = "Machine · %s", translations = [Translation(ZH_CN, "指定设备 · %s")])
	MACHINE_SCOPE,

	@Trans(source = "Entire team", translations = [Translation(ZH_CN, "整个团队")])
	ALL_SCOPE,

	@Trans(source = "%s gets %s", translations = [Translation(ZH_CN, "授予 %s %s权限")])
	GRANT_TO,

	@Trans(source = "%s · %s · %s · %s", translations = [Translation(ZH_CN, "%s · %s · %s · %s")])
	PORT,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$DETAIL_PREFIX.$name", *arguments)
}
