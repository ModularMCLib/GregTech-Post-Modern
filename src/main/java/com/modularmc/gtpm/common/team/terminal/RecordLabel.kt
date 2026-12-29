package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

private const val DETAIL_PREFIX = "gtpm.tooltip.team.detail"

@TransPrefix(valuePrefix = DETAIL_PREFIX)
internal enum class RecordLabel {
	@Variant("organization", "Team · %s", [Translation(ZH_CN, "团队 · %s")])
	ORGANIZATION,

	@Variant("admission", "Admission · %s", [Translation(ZH_CN, "加入方式 · %s")])
	ADMISSION,

	@Variant("visibility", "Visibility · %s", [Translation(ZH_CN, "可见性 · %s")])
	VISIBILITY,

	@Variant("joined", "Membership · %s", [Translation(ZH_CN, "成员身份 · %s")])
	JOINED,

	@Variant("leader", "Leader · %s", [Translation(ZH_CN, "队长 · %s")])
	LEADER,

	@Variant("source", "Source · %s", [Translation(ZH_CN, "来源 · %s")])
	SOURCE,

	@Variant("department", "Department · %s", [Translation(ZH_CN, "部门 · %s")])
	DEPARTMENT,

	@Variant("position", "Position · %s", [Translation(ZH_CN, "岗位 · %s")])
	POSITION,

	@Variant("role", "Role · %s", [Translation(ZH_CN, "角色 · %s")])
	ROLE,

	@Variant("member", "Member", [Translation(ZH_CN, "成员")])
	MEMBER,

	@Variant("online", "Online", [Translation(ZH_CN, "在线")])
	ONLINE,

	@Variant("offline", "Offline", [Translation(ZH_CN, "离线")])
	OFFLINE,

	@Variant("invites", "Invitations", [Translation(ZH_CN, "邀请与申请")])
	INVITES,

	@Variant("rights", "Machine permissions", [Translation(ZH_CN, "机器权限")])
	RIGHTS,

	@Variant("scope", "Scope · %s", [Translation(ZH_CN, "范围 · %s")])
	SCOPE,

	@Variant("reviewer", "Reviewer · %s", [Translation(ZH_CN, "审核人 · %s")])
	REVIEWER,

	@Variant("votes", "Votes · %s / %s", [Translation(ZH_CN, "已投票 · %s / %s")])
	VOTES,

	@Variant("execution", "Execution · %s", [Translation(ZH_CN, "执行状态 · %s")])
	EXECUTION,

	@Variant("created", "Submitted · %s", [Translation(ZH_CN, "提交时间 · %s")])
	CREATED,

	@Variant("until", "Expires · %s", [Translation(ZH_CN, "到期时间 · %s")])
	UNTIL,

	@Variant("included", "Affected machines · %s", [Translation(ZH_CN, "涉及设备 · %s 台")])
	INCLUDED,

	@Variant("recipient", "Recipient · %s", [Translation(ZH_CN, "接收方 · %s")])
	RECIPIENT,

	@Variant("location", "Location · %s", [Translation(ZH_CN, "位置 · %s")])
	LOCATION,

	@Variant("plan", "Archive plan · %s", [Translation(ZH_CN, "归档计划 · %s")])
	PLAN,

	@Variant("port_count", "Configured port rules · %s", [Translation(ZH_CN, "已配置端口规则 · %s 条")])
	PORT_COUNT,

	@Variant("unassigned", "Unassigned", [Translation(ZH_CN, "未分配")])
	UNASSIGNED,

	@Variant("pending", "Pending · %s", [Translation(ZH_CN, "待审批 · %s")])
	PENDING,

	@Variant("receive", "Awaiting acceptance", [Translation(ZH_CN, "待接收")])
	RECEIVE,

	@Variant("urgent", "This request is out of date.", [Translation(ZH_CN, "该申请依据的版本已过期。")])
	URGENT,

	@Variant("deferred", "Needs a separate reviewer", [Translation(ZH_CN, "需其他审批人处理")])
	DEFERRED,

	@Variant("since", "Joined · %s", [Translation(ZH_CN, "入队时间 · %s")])
	SINCE,

	@Variant("by", "Invited by %s", [Translation(ZH_CN, "邀请人 · %s")])
	BY,

	@Variant("conflict", "Already in a primary team. Resolve that membership first.", [Translation(ZH_CN, "已有主职，需先处理原主职关系。")])
	CONFLICT,

	@Variant("summary", "%s online · %s members", [Translation(ZH_CN, "在线 %s · 在队 %s")])
	SUMMARY,

	@Variant("machines", "%s registered machines", [Translation(ZH_CN, "登记设备 %s 台")])
	MACHINES,

	@Variant("last_sync", "Last verified · %s", [Translation(ZH_CN, "上次核验 · %s")])
	LAST_SYNC,

	@Variant("paused", "Verification suspended. Showing the last confirmed roster.", [Translation(ZH_CN, "核验已暂停，显示上次确认的名册。")])
	PAUSED,

	@Variant("independent", "Independent membership", [Translation(ZH_CN, "独立加入")])
	INDEPENDENT,

	@Variant("effective", "Effective", [Translation(ZH_CN, "已生效")])
	EFFECTIVE,

	@Variant("parent", "Parent team", [Translation(ZH_CN, "母团队")])
	PARENT,

	@Variant("child", "Child team", [Translation(ZH_CN, "下属团队")])
	CHILD,

	@Variant("application", "Pending application", [Translation(ZH_CN, "等待接纳")])
	APPLICATION,

	@Variant("participants", "Participants · %s", [Translation(ZH_CN, "项目成员 · %s")])
	PARTICIPANTS,

	@Variant("rule", "Effective policy · %s", [Translation(ZH_CN, "生效规则 · %s")])
	RULE,

	@Variant("policy_source", "Policy set by %s", [Translation(ZH_CN, "规则来自 · %s")])
	POLICY_SOURCE,

	@Variant("external_leader", "External leader · %s", [Translation(ZH_CN, "外部队长 · %s")])
	EXTERNAL_LEADER,

	@Variant("stale_role", "Primary membership required for leadership", [Translation(ZH_CN, "接任队长需本队主职")])
	STALE_ROLE,

	@Variant("reviewer_role", "Reviewer", [Translation(ZH_CN, "审批人")])
	REVIEWER_ROLE,

	@Variant("voted", "Approved by %s", [Translation(ZH_CN, "赞成票 · %s")])
	VOTED,

	@Variant("raw", "Original request · %s", [Translation(ZH_CN, "原始申请 · %s")])
	RAW,

	@Variant("target", "Target · %s", [Translation(ZH_CN, "涉及对象 · %s")])
	TARGET,

	@Variant("impact", "Impact", [Translation(ZH_CN, "执行影响")])
	IMPACT,

	@Variant("submitted", "Submitted", [Translation(ZH_CN, "已提交")])
	SUBMITTED,

	@Variant("waiting", "Waiting for approval", [Translation(ZH_CN, "等待审核")])
	WAITING,

	@Variant("archive_count", "%s · %s machines", [Translation(ZH_CN, "%s · %s 台")])
	ARCHIVE_COUNT,

	@Variant("department_entry", "Department", [Translation(ZH_CN, "部门")])
	DEPARTMENT_ENTRY,

	@Variant("position_entry", "Position", [Translation(ZH_CN, "岗位")])
	POSITION_ENTRY,

	@Variant("assignment_entry", "Assignment", [Translation(ZH_CN, "任职")])
	ASSIGNMENT_ENTRY,

	@Variant("project_entry", "Project", [Translation(ZH_CN, "项目")])
	PROJECT_ENTRY,

	@Variant("created_at", "Created · %s", [Translation(ZH_CN, "成立时间 · %s")])
	CREATED_AT,

	@Variant("no_provider", "No provider installed", [Translation(ZH_CN, "尚未接入外部提供者")])
	NO_PROVIDER,

	@Variant("system", "System", [Translation(ZH_CN, "系统")])
	SYSTEM,

	@Variant("register", "Register machine", [Translation(ZH_CN, "登记设备")])
	REGISTER,

	@Variant("remove_asset", "Remove machine", [Translation(ZH_CN, "注销设备")])
	REMOVE_ASSET,

	@Variant("accept_asset", "Receive machine", [Translation(ZH_CN, "接收设备")])
	ACCEPT_ASSET,

	@Variant("transfer_asset", "Transfer machine", [Translation(ZH_CN, "转让设备")])
	TRANSFER_ASSET,

	@Variant("apply", "Apply to join", [Translation(ZH_CN, "申请入队")])
	APPLY,

	@Variant("join", "Join team", [Translation(ZH_CN, "加入团队")])
	JOIN,

	@Variant("complete", "Research complete", [Translation(ZH_CN, "科研完成")])
	COMPLETE,

	@Variant("reconcile", "Check roster", [Translation(ZH_CN, "核对外部名册")])
	RECONCILE,

	@Variant("process", "Execute request", [Translation(ZH_CN, "执行申请")])
	PROCESS,

	@Variant("expire", "Request expired", [Translation(ZH_CN, "申请过期")])
	EXPIRE,

	@Variant("request", "Submit request", [Translation(ZH_CN, "提交申请")])
	REQUEST,

	@Variant("handover", "Transfer to %s", [Translation(ZH_CN, "移交给 %s")])
	HANDOVER,

	@Variant("review_needed", "Too few eligible reviewers to reach the required vote count.", [Translation(ZH_CN, "可投票的审批人数不足，无法达到通过票数。")])
	REVIEW_NEEDED,

	@Variant("machine_scope", "Machine · %s", [Translation(ZH_CN, "指定设备 · %s")])
	MACHINE_SCOPE,

	@Variant("all_scope", "Entire team", [Translation(ZH_CN, "整个团队")])
	ALL_SCOPE,

	@Variant("grant_to", "%s gets %s", [Translation(ZH_CN, "授予 %s %s权限")])
	GRANT_TO,

	@Variant("port", "%s · %s · %s · %s", [Translation(ZH_CN, "%s · %s · %s · %s")])
	PORT,
	;

	private val key = "$DETAIL_PREFIX.${name.lowercase()}"

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)
}
