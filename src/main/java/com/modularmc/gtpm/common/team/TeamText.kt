package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.TeamErrorCode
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

	val pages = mapOf(
		"teams" to line("page.teams", "Teams", "我的团队"),
		"overview" to line("page.overview", "Overview", "组织档案"),
		"people" to line("page.people", "Members", "人员与邀请"),
		"tree" to line("page.tree", "Structure", "部门与岗位"),
		"roles" to line("page.roles", "Access", "角色与授权"),
		"assets" to line("page.assets", "Assets", "资产台账"),
		"approval" to line("page.approval", "Requests", "审批中心"),
		"relations" to line("page.relations", "Relations", "集团与联盟"),
		"external" to line("page.external", "Bindings", "外部绑定"),
		"archive" to line("page.archive", "Archive", "归档处置"),
		"audit" to line("page.audit", "Audit", "审计记录"),
		"research" to line("page.research", "Research", "科研权益"),
	)

	val hints = mapOf(
		"default" to line("hint.default", "Select a row or enter arguments", "选择记录或填写参数"),
		"create" to line("hint.create", "Team name", "输入团队名称"),
		"invite" to line("hint.invite", "Player UUID and membership type", "玩家 UUID 和主兼职类型"),
		"admission" to line("hint.admission", "Example  OPEN PUBLIC", "例 OPEN PUBLIC"),
		"profile" to line("hint.profile", "Name, tag, description separated by bars", "名称、简称、简介用竖线分隔"),
		"department" to line("hint.department", "Parent UUID or dash, then name", "上级 UUID 或 - 及名称"),
		"position" to line("hint.position", "Department UUID or dash, then name", "部门 UUID 或 - 及名称"),
		"assign" to line("hint.assign", "Player UUID and position UUID", "玩家 UUID 岗位 UUID"),
		"role" to line("hint.role", "Role and comma-separated permissions", "角色名 权限键列表"),
		"appoint" to line("hint.appoint", "Player, role, scope, expiry", "玩家、角色、范围、到期时间"),
		"grant" to line("hint.grant", "Player, permission, scope, expiry", "玩家、权限、范围、到期时间"),
		"policy" to line("hint.policy", "Use and break (true/false)", "兼职使用和拆除 (true/false)"),
		"plan" to line("hint.plan", "Asset and FREEZE, PUBLIC or TRANSFER", "实例 FREEZE / PUBLIC / TRANSFER"),
		"offer" to line("hint.offer", "Asset and team:UUID or player:UUID", "实例 team:UUID 或 player:UUID"),
		"reviewer" to line("hint.reviewer", "Player UUID and add or remove", "玩家 UUID add / remove"),
		"bind" to line("hint.bind", "Provider ID and external UUID", "提供者键 外部 UUID"),
		"candidate" to line("hint.candidate", "UUID and accept or decline", "UUID accept / decline"),
		"port" to line("hint.port", "Asset ID, side, medium, in/out, rule", "实例、面、介质、方向、规则"),
		"dispose" to line("hint.dispose", "Asset and restore, public or freeze", "实例 restore / public / freeze"),
		"archive" to line("hint.archive", "Archive with the current asset plan", "确认按当前方案归档"),
	)

	val values = mapOf(
		"create" to line("value.create", "Create", "创建团队"),
		"personal" to line("value.personal", "Personal", "切回个人"),
		"represent" to line("value.represent", "Work for team", "切换工作身份"),
		"profile" to line("value.profile", "Edit profile", "编辑档案"),
		"admission" to line("value.admission", "Admission", "加入策略"),
		"leave" to line("value.leave", "Leave", "退出团队"),
		"primary" to line("value.primary", "Apply for primary", "申请主职"),
		"join" to line("value.join", "Apply part-time", "申请兼职"),
		"accept" to line("value.accept", "Accept", "接受"),
		"decline" to line("value.decline", "Decline", "拒绝"),
		"invite" to line("value.invite", "Invite", "邀请"),
		"transfer" to line("value.transfer", "Transfer", "移交队长"),
		"remove" to line("value.remove", "Remove", "移除"),
		"ban" to line("value.ban", "Ban", "封禁"),
		"unban" to line("value.unban", "Unban", "解封"),
		"department" to line("value.department", "Department", "新建部门"),
		"move" to line("value.move", "Move", "移动部门"),
		"position" to line("value.position", "Position", "新建岗位"),
		"assign" to line("value.assign", "Assign position", "任职"),
		"project" to line("value.project", "Project", "新建项目"),
		"participate" to line("value.participate", "Participate", "加入项目"),
		"retire" to line("value.retire", "Retire", "撤销组织项"),
		"grant" to line("value.grant", "Grant", "授权"),
		"role" to line("value.role", "Create role", "创建角色"),
		"appoint" to line("value.appoint", "Assign role", "分配角色"),
		"policy" to line("value.policy", "Part-time rights", "兼职权限"),
		"revoke" to line("value.revoke", "Revoke", "撤销授权"),
		"benefit" to line("value.benefit", "Benefit", "兼职待遇"),
		"dispose" to line("value.dispose", "Dispose", "处置资产"),
		"plan" to line("value.plan", "Plan", "归档计划"),
		"archive" to line("value.archive", "Archive", "归档"),
		"classify" to line("value.classify", "Classify", "分类"),
		"port" to line("value.port", "Port", "自动化端口"),
		"offer" to line("value.offer", "Offer", "提交移交"),
		"acceptasset" to line("value.acceptasset", "Accept asset", "接收资产"),
		"recover" to line("value.recover", "Recover", "恢复团队"),
		"approve" to line("value.approve", "Approve", "批准"),
		"reject" to line("value.reject", "Reject", "驳回"),
		"reviewer" to line("value.reviewer", "Reviewer", "设置审批人"),
		"quorum" to line("value.quorum", "Votes required", "审批人数"),
		"cancel" to line("value.cancel", "Cancel", "撤回"),
		"parent" to line("value.parent", "Request affiliation", "申请隶属"),
		"attach" to line("value.attach", "Attach", "接纳下属"),
		"detach" to line("value.detach", "Detach", "解除隶属"),
		"rule" to line("value.rule", "Rule", "制度"),
		"alliance" to line("value.alliance", "Alliance", "新建联盟"),
		"sign" to line("value.sign", "Sign", "申请参盟"),
		"admit" to line("value.admit", "Admit team", "批准参盟"),
		"exit" to line("value.exit", "Exit", "退出联盟"),
		"share" to line("value.share", "Share", "联盟共享"),
		"bind" to line("value.bind", "Bind", "绑定"),
		"binding" to line("value.binding", "Binding", "绑定策略"),
		"pause" to line("value.pause", "Pause", "暂停"),
		"resume" to line("value.resume", "Resume", "恢复绑定"),
		"unbind" to line("value.unbind", "Unbind", "解绑"),
		"candidate" to line("value.candidate", "Candidate", "队长候选"),
		"refuse" to line("value.refuse", "Decline sync", "拒绝同步"),
		"allow" to line("value.allow", "Allow sync", "允许同步"),
		"view" to line("value.view", "View", "查看"),
		"place" to line("value.place", "Place", "建造"),
		"run" to line("value.run", "Run", "启停"),
		"configure" to line("value.configure", "Configure", "配置"),
		"break" to line("value.break", "Break", "拆除"),
		"insert" to line("value.insert", "Insert", "存入"),
		"extract" to line("value.extract", "Extract", "取出"),
		"active" to line("value.active", "Active", "有效"),
		"archived" to line("value.archived", "Archived", "已归档"),
		"suspended" to line("value.suspended", "Suspended", "暂停"),
		"ended" to line("value.ended", "Ended", "已结束"),
		"part_time" to line("value.part_time", "Part-time", "兼职"),
		"public" to line("value.public", "Public", "公开"),
		"private" to line("value.private", "Private", "私有"),
		"discoverable" to line("value.discoverable", "Discoverable", "可发现"),
		"invite_only" to line("value.invite_only", "Invite only", "仅限邀请"),
		"approval" to line("value.approval", "Approval required", "需审批"),
		"closed" to line("value.closed", "Closed", "关闭加入"),
		"open" to line("value.open", "Open", "开放加入"),
		"pending" to line("value.pending", "Pending", "待审批"),
		"approved" to line("value.approved", "Approved", "已批准"),
		"rejected" to line("value.rejected", "Rejected", "已驳回"),
		"expired" to line("value.expired", "Expired", "已过期"),
		"withdrawn" to line("value.withdrawn", "Withdrawn", "已撤回"),
		"waiting" to line("value.waiting", "Waiting", "等待执行"),
		"applied" to line("value.applied", "Applied", "已执行"),
		"failed" to line("value.failed", "Failed", "执行失败"),
		"cancelled" to line("value.cancelled", "Cancelled", "已取消"),
		"paused" to line("value.paused", "Paused", "已暂停"),
		"unbound" to line("value.unbound", "Unbound", "已解绑"),
		"frozen" to line("value.frozen", "Frozen", "冻结"),
		"held" to line("value.held", "Held", "保留"),
		"freeze" to line("value.freeze", "Freeze", "冻结"),
		"before" to line("value.before", "Before", "先处置"),
		"member" to line("value.member", "Member", "成员"),
		"officer" to line("value.officer", "Officer", "管理员"),
		"ally" to line("value.ally", "Ally", "盟友"),
		"owner" to line("value.owner", "Owner", "队长"),
		"invited" to line("value.invited", "Invited", "已邀请"),
		"main" to line("value.main", "Primary", "主职"),
		"handover" to line("value.handover", "Transfer leadership", "移交队长"),
		"asset_transfer" to line("value.asset_transfer", "Transfer ownership", "转让产权"),
	)

	val errors = mapOf(
		"stale_revision" to line("error.stale_revision", "Data changed. Refresh and try again.", "记录已更新，请刷新后重试"),
		"team_not_found" to line("error.team_not_found", "Team unavailable", "团队不存在或不可见"),
		"team_archived" to line("error.team_archived", "This team is archived", "团队已归档"),
		"invalid_name" to line("error.invalid_name", "Enter a valid name", "名称无效"),
		"name_already_used" to line("error.name_already_used", "This team name is taken", "团队名称已被使用"),
		"already_member" to line("error.already_member", "Already a member or awaiting a decision", "已经加入或正在等待处理"),
		"not_member" to line("error.not_member", "No active membership", "没有有效成员资格"),
		"primary_already_assigned" to line("error.primary_already_assigned", "Leave your current primary team first", "请先退出当前主职团队"),
		"primary_required" to line("error.primary_required", "Primary membership required", "需要主职资格"),
		"leader_required" to line("error.leader_required", "Only the team leader can do this", "需要队长权限"),
		"leader_cannot_leave" to line("error.leader_cannot_leave", "Transfer leadership before leaving", "请先移交队长"),
		"leadership_target_invalid" to line("error.leadership_target_invalid", "The candidate cannot lead this team", "候选人不符合交接条件"),
		"invite_not_found" to line("error.invite_not_found", "Invitation or application unavailable", "邀请或申请不存在"),
		"invite_expired" to line("error.invite_expired", "Invitation or application expired", "邀请或申请已过期"),
		"invite_revoked" to line("error.invite_revoked", "This request has already been handled", "邀请或申请已处理"),
		"invalid_work_context" to line("error.invalid_work_context", "You cannot build for this owner", "当前无权代表该主体建造"),
		"access_denied" to line("error.access_denied", "Permission denied", "无权执行该操作"),
		"external_binding_conflict" to line("error.external_binding_conflict", "One of these teams is already bound", "其中一个团队已绑定"),
		"invalid_argument" to line("error.invalid_argument", "Check the operation arguments", "操作参数无效"),
		"unknown_operation" to line("error.unknown_operation", "Unknown operation", "未知操作"),
		"conflict" to line("error.conflict", "This operation conflicts with the current state", "操作与当前状态冲突"),
		"provider_unavailable" to line("error.provider_unavailable", "The provider is unavailable", "外部来源暂不可用"),
	)

	fun error(code: TeamErrorCode) = errors.getValue(code.name.lowercase()).component()
	fun value(name: String): Component = values[name.lowercase()]?.component() ?: Component.literal(name)
	fun value(entry: Enum<*>) = value(when (entry.name) {
		"PRIMARY" -> "main"
		"TRANSFER" -> "asset_transfer"
		else -> entry.name
	})
}

internal operator fun TipSpec.Template.invoke(vararg arguments: Any): Component = component(*arguments)
