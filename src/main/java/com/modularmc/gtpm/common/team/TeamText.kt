package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.tooltip.TipSpec
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE

import com.modularmc.registrate.localization.MinecraftLocale

import net.minecraft.network.chat.Component

/** The same template supplies the data generator and both sides of the menu. */
object TeamText {
	private fun line(id: String, english: String, chinese: String) = REGISTRATE.tipText("team.$id") {
		it.source(english).translation(MinecraftLocale.ZH_CN, chinese)
	}

	val title = line("title", "Team terminal", "团队终端")
	val heading = line("heading", "%s   %s   %s/%s", "%s   %s   %s/%s")
	val work = line("work", "Working as %s", "工作身份  %s")
	val personal = line("personal", "Personal", "个人")
	val confirm = line("confirm", "Confirm", "确认操作")
	val readonly = line("readonly", "Read only", "只读")
	val updated = line("updated", "Data changed. Review your selection.", "记录已更新，请重新确认")
	val registered = line("registered", "Recorded %s", "已登记 %s")
	val success = line("success", "Completed at revision %s", "操作成功  #%s")
	val empty = line("empty", "No visible records", "暂无可见记录")
	val team = line("team", "%s · %s · revision %s", "%s · %s · 版本 %s")
	val member = line("member", "%s · %s", "%s · %s")
	val invitation = line("invitation", "%s · %s · %s", "%s · %s · %s")
	val asset = line("asset", "%s · %s · %s", "%s · %s · %s")
	val item = line("item", "%s · %s", "%s · %s")
	val access = line("access", "%s   %s", "%s   %s")
	val detail = line("detail", "%s   %s   %s", "%s   %s   %s")
	val status = line("status", "%s   %s   #%s", "%s   %s   #%s")
	val assignment = line("assignment", "Assignment  %s  %s", "任职  %s  %s")
	val department = line("department", "Department  %s", "部门  %s")
	val role = line("role", "Role  %s  %s", "角色  %s  %s")
	val grant = line("grant", "%s · %s · scope %s · expires %s", "%s · %s · 范围 %s · 到期 %s")
	val permanent = line("permanent", "Never", "永久")
	val audit = line("audit", "%s · %s · %s · %s · %s", "%s · %s · %s · %s · %s")
	val position = line("position", "Position  %s", "岗位  %s")
	val project = line("project", "Project  %s", "项目  %s")
	val application = line("application", "Application", "申请")
	val invited = line("invited", "Invitation", "邀请")
	val allow = line("allow", "Allowed", "允许")
	val deny = line("deny", "Restricted", "受限")
	val online = line("online", "Loaded", "已加载")
	val offline = line("offline", "Unloaded", "未加载")
	val group = line("group", "Group", "集团")
	val leader = line("leader", "Team leader", "队长")
	val owner = line("owner", "Team ID  %s", "团队 ID  %s")
	val type = line("type", "GTPM team", "GTPM 团队")
	val name = line("name", "Team  %s", "团队  %s")

	private fun page(id: String, en: String, zh: String) = id to line("page.$id", en, zh)
	private fun hint(id: String, en: String, zh: String) = id to line("hint.$id", en, zh)
	private fun value(id: String, en: String, zh: String) = id to line("value.$id", en, zh)
	private fun error(id: String, en: String, zh: String) = id to line("error.$id", en, zh)

	val pages = mapOf(
		page("teams", "Teams", "我的团队"),
		page("overview", "Overview", "组织档案"),
		page("people", "Members", "人员与邀请"),
		page("tree", "Structure", "部门与岗位"),
		page("roles", "Access", "角色与授权"),
		page("assets", "Assets", "资产台账"),
		page("approval", "Requests", "审批中心"),
		page("relations", "Relations", "集团与联盟"),
		page("external", "Bindings", "外部绑定"),
		page("archive", "Archive", "归档处置"),
		page("audit", "Audit", "审计记录"),
		page("research", "Research", "科研权益"),
	)

	val hints = mapOf(
		hint("research", "Mode and optional scope UUID", "共享模式和可选范围 UUID"),
		hint("business", "Operation ID and arguments", "业务操作键及参数"),
		hint("acceptasset", "Select the offered asset", "选择待接收的资产"),
		hint("default", "Select a row or enter arguments", "选择记录或填写参数"),
		hint("create", "Team name", "输入团队名称"),
		hint("invite", "Player UUID and membership type", "玩家 UUID 和主兼职类型"),
		hint("admission", "Example  OPEN PUBLIC", "例 OPEN PUBLIC"),
		hint("profile", "Name, tag, description separated by bars", "名称、简称、简介用竖线分隔"),
		hint("department", "Parent UUID or dash, then name", "上级 UUID 或 - 及名称"),
		hint("position", "Department UUID or dash, then name", "部门 UUID 或 - 及名称"),
		hint("assign", "Player UUID and position UUID", "玩家 UUID 岗位 UUID"),
		hint("role", "Role and comma-separated permissions", "角色名 权限键列表"),
		hint("appoint", "Player, role, scope, expiry", "玩家、角色、范围、到期时间"),
		hint("grant", "Player, permission, scope, expiry", "玩家、权限、范围、到期时间"),
		hint("policy", "Use and break (true/false)", "兼职使用和拆除 (true/false)"),
		hint("plan", "Asset and FREEZE, PUBLIC or TRANSFER", "实例 FREEZE / PUBLIC / TRANSFER"),
		hint("offer", "Asset and team:UUID or player:UUID", "实例 team:UUID 或 player:UUID"),
		hint("reviewer", "Player UUID and add or remove", "玩家 UUID add / remove"),
		hint("bind", "Provider ID and external UUID", "提供者键 外部 UUID"),
		hint("candidate", "UUID and accept or decline", "UUID accept / decline"),
		hint("port", "Asset ID, side, medium, in/out, rule", "实例、面、介质、方向、规则"),
		hint("dispose", "Asset and restore, public or freeze", "实例 restore / public / freeze"),
		hint("archive", "Archive with the current asset plan", "确认按当前方案归档"),
	)

	val values = mapOf(
		value("research", "Research policy", "科研策略"),
		value("business", "Business request", "业务申请"),
		value("continue_current", "Finish current step", "完成本步骤"),
		value("continue_in_flight", "Finish work in progress", "完成在途任务"),
		value("cancel_and_settle", "Cancel and settle", "取消并结算"),
		value("members", "Share with members", "在队共享"),
		value("participants", "Permanent for participants", "参与者永久授予"),
		value("position_scope", "By position", "按岗位授权"),
		value("project_scope", "By project", "按项目授权"),
		value("candidate_pending", "Proposed leader", "候选队长"),
		value("create", "Create", "创建团队"),
		value("personal", "Personal", "切回个人"),
		value("represent", "Work for team", "切换工作身份"),
		value("profile", "Edit profile", "编辑档案"),
		value("admission", "Admission", "加入策略"),
		value("leave", "Leave", "退出团队"),
		value("primary", "Apply for primary", "申请主职"),
		value("join", "Apply part-time", "申请兼职"),
		value("accept", "Accept", "接受"),
		value("decline", "Decline", "拒绝"),
		value("invite", "Invite", "邀请"),
		value("transfer", "Transfer", "移交队长"),
		value("remove", "Remove", "移除"),
		value("ban", "Ban", "封禁"),
		value("unban", "Unban", "解封"),
		value("department", "Department", "新建部门"),
		value("move", "Move", "移动部门"),
		value("position", "Position", "新建岗位"),
		value("assign", "Assign position", "任职"),
		value("project", "Project", "新建项目"),
		value("participate", "Participate", "加入项目"),
		value("retire", "Retire", "撤销组织项"),
		value("grant", "Grant", "授权"),
		value("role", "Create role", "创建角色"),
		value("appoint", "Assign role", "分配角色"),
		value("policy", "Part-time rights", "兼职权限"),
		value("revoke", "Revoke", "撤销授权"),
		value("benefit", "Benefit", "兼职待遇"),
		value("dispose", "Dispose", "处置资产"),
		value("plan", "Plan", "归档计划"),
		value("archive", "Archive", "归档"),
		value("classify", "Classify", "分类"),
		value("port", "Port", "自动化端口"),
		value("offer", "Offer", "提交移交"),
		value("acceptasset", "Accept asset", "接收资产"),
		value("recover", "Recover", "恢复团队"),
		value("approve", "Approve", "批准"),
		value("reject", "Reject", "驳回"),
		value("reviewer", "Reviewer", "设置审批人"),
		value("quorum", "Votes required", "审批人数"),
		value("cancel", "Cancel", "撤回"),
		value("parent", "Request affiliation", "申请隶属"),
		value("attach", "Attach", "接纳下属"),
		value("detach", "Detach", "解除隶属"),
		value("rule", "Rule", "制度"),
		value("alliance", "Alliance", "新建联盟"),
		value("sign", "Sign", "申请参盟"),
		value("admit", "Admit team", "批准参盟"),
		value("exit", "Exit", "退出联盟"),
		value("share", "Share", "联盟共享"),
		value("bind", "Bind", "绑定"),
		value("binding", "Binding", "绑定策略"),
		value("pause", "Pause", "暂停"),
		value("resume", "Resume", "恢复绑定"),
		value("unbind", "Unbind", "解绑"),
		value("candidate", "Candidate", "队长候选"),
		value("refuse", "Decline sync", "拒绝同步"),
		value("allow", "Allow sync", "允许同步"),
		value("view", "View", "查看"),
		value("place", "Place", "建造"),
		value("run", "Run", "启停"),
		value("configure", "Configure", "配置"),
		value("break", "Break", "拆除"),
		value("insert", "Insert", "存入"),
		value("extract", "Extract", "取出"),
		value("active", "Active", "有效"),
		value("archived", "Archived", "已归档"),
		value("suspended", "Suspended", "暂停"),
		value("ended", "Ended", "已结束"),
		value("part_time", "Part-time", "兼职"),
		value("public", "Public", "公开"),
		value("private", "Private", "私有"),
		value("discoverable", "Discoverable", "可发现"),
		value("invite_only", "Invite only", "仅限邀请"),
		value("approval", "Approval required", "需审批"),
		value("closed", "Closed", "关闭加入"),
		value("open", "Open", "开放加入"),
		value("pending", "Pending", "待审批"),
		value("approved", "Approved", "已批准"),
		value("rejected", "Rejected", "已驳回"),
		value("expired", "Expired", "已过期"),
		value("withdrawn", "Withdrawn", "已撤回"),
		value("waiting", "Waiting", "等待执行"),
		value("applied", "Applied", "已执行"),
		value("failed", "Failed", "执行失败"),
		value("cancelled", "Cancelled", "已取消"),
		value("paused", "Paused", "已暂停"),
		value("unbound", "Unbound", "已解绑"),
		value("frozen", "Frozen", "冻结"),
		value("held", "Held", "保留"),
		value("freeze", "Freeze", "冻结"),
		value("before", "Before", "先处置"),
		value("member", "Member", "成员"),
		value("officer", "Officer", "管理员"),
		value("ally", "Ally", "盟友"),
		value("owner", "Owner", "队长"),
		value("invited", "Invited", "已邀请"),
		value("main", "Primary", "主职"),
		value("handover", "Transfer leadership", "移交队长"),
		value("asset_transfer", "Transfer ownership", "转让产权"),
	)

	val errors = mapOf(
		error("stale_revision", "Data changed. Refresh and try again.", "记录已更新，请刷新后重试"),
		error("team_not_found", "Team unavailable", "团队不存在或不可见"),
		error("team_archived", "This team is archived", "团队已归档"),
		error("invalid_name", "Enter a valid name", "名称无效"),
		error("name_already_used", "This team name is taken", "团队名称已被使用"),
		error("already_member", "Already a member or awaiting a decision", "已经加入或正在等待处理"),
		error("not_member", "No active membership", "没有有效成员资格"),
		error("primary_already_assigned", "Leave your current primary team first", "请先退出当前主职团队"),
		error("primary_required", "Primary membership required", "需要主职资格"),
		error("leader_required", "Only the team leader can do this", "需要队长权限"),
		error("leader_cannot_leave", "Transfer leadership before leaving", "请先移交队长"),
		error("leadership_target_invalid", "The candidate cannot lead this team", "候选人不符合交接条件"),
		error("invite_not_found", "Invitation or application unavailable", "邀请或申请不存在"),
		error("invite_expired", "Invitation or application expired", "邀请或申请已过期"),
		error("invite_revoked", "This request has already been handled", "邀请或申请已处理"),
		error("invalid_work_context", "You cannot build for this owner", "当前无权代表该主体建造"),
		error("access_denied", "Permission denied", "无权执行该操作"),
		error("external_binding_conflict", "One of these teams is already bound", "其中一个团队已绑定"),
		error("invalid_argument", "Check the operation arguments", "操作参数无效"),
		error("unknown_operation", "Unknown operation", "未知操作"),
		error("conflict", "This operation conflicts with the current state", "操作与当前状态冲突"),
		error("provider_unavailable", "The provider is unavailable", "外部来源暂不可用"),
	)

	fun error(code: TeamErrorCode) = errors.getValue(code.name.lowercase()).component()

	internal fun record(row: Any): Component = when (row) {
		is Component -> row
		is DepartmentRecord -> item(row.id.toString(), department(row.name))
		is PositionRecord -> item(row.id.toString(), position(row.name))
		is AssignmentRecord -> item(row.id.toString(), assignment(row.playerId.toString(), row.positionId.orElse(null)?.toString().orEmpty()))
		is RoleDefinition -> role(row.key.path.substringAfterLast('/'), row.permissions.joinToString())
		is RoleBinding -> item(row.id.toString(), grant(row.playerId.toString(), row.role.path.substringAfterLast('/'), row.scope, expiry(row.expiresAt)))
		is TeamGrant -> item(row.id.toString(), grant(row.playerId.toString(), row.permission.toString(), row.scope, expiry(row.expiresAt)))
		is GroupLink -> detail((if (row.active) group else application)(), row.parent.value.toString(), row.child.value.toString())
		is AllianceMember -> detail(row.alliance.toString(), row.teamId.value.toString(), value(if (row.active) "active" else "pending"))
		is AuditRecord -> audit(row.action.toString(), value(row.result), row.reason, row.actorId.toString(), row.at)
		else -> Component.literal(row.toString().take(320))
	}

	private fun expiry(time: Long) = if (time == 0L) permanent() else Component.literal(time.toString())

	fun value(name: String): Component = values[name.lowercase()]?.component() ?: Component.literal(name)
	fun value(entry: Enum<*>) = value(
		when (entry.name) {
			"PRIMARY" -> "main"
			"POSITION" -> "position_scope"
			"PROJECT" -> "project_scope"
			"TRANSFER" -> "asset_transfer"
			else -> entry.name
		},
	)
}

internal operator fun TipSpec.Template.invoke(vararg arguments: Any): Component = component(*arguments)
