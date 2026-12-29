package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.data.lang.EnumText
import com.modularmc.gtpm.data.lang.enumKey

import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component

internal fun valueLabel(name: String): Component = Component.translatableWithFallback(enumKey(TEAM_VALUE, name), name)
internal fun valueLabel(entry: Enum<*>): Component = valueLabel(entry.name)

private const val RECORD_PREFIX = "gtpm.tooltip.team.record"

@TransPrefix(namePrefix = RECORD_PREFIX)
internal enum class TeamText {
	@EnumText("%s · %s · revision %s", "%s · %s · 版本 %s")
	TEAM,

	@EnumText("%s · %s", "%s · %s")
	MEMBER,

	@EnumText("%s · %s · %s", "%s · %s · %s")
	INVITATION,

	@EnumText("%s · %s · %s", "%s · %s · %s")
	ASSET,

	@EnumText("%s · %s", "%s · %s")
	ITEM,

	@EnumText("%s   %s", "%s   %s")
	ACCESS,

	@EnumText("%s   %s   %s", "%s   %s   %s")
	DETAIL,

	@EnumText("%s   %s   #%s", "%s   %s   #%s")
	STATUS,

	@EnumText("Assignment  %s  %s", "任职  %s  %s")
	ASSIGNMENT,

	@EnumText("Department  %s", "部门  %s")
	DEPARTMENT,

	@EnumText("Role  %s  %s", "角色  %s  %s")
	ROLE,

	@EnumText("%s · %s · scope %s · expires %s", "%s · %s · 范围 %s · 到期 %s")
	GRANT,

	@EnumText("Contribute quest progress", "贡献任务进度")
	QUEST_CONTRIBUTE,

	@EnumText("Never", "永久")
	PERMANENT,

	@EnumText("%s · %s · %s · %s · %s", "%s · %s · %s · %s · %s")
	AUDIT,

	@EnumText("Position  %s", "岗位  %s")
	POSITION,

	@EnumText("Project  %s", "项目  %s")
	PROJECT,

	@EnumText("Application", "申请")
	APPLICATION,

	@EnumText("Invitation", "邀请")
	INVITED,

	@EnumText("Allowed", "允许")
	ALLOW,

	@EnumText("Restricted", "受限")
	DENY,

	@EnumText("Loaded", "已加载")
	ONLINE,

	@EnumText("Unloaded", "未加载")
	OFFLINE,

	@EnumText("Group", "集团")
	GROUP,

	@EnumText("Team leader", "队长")
	LEADER,

	@EnumText("Team  %s", "团队  %s")
	NAME,
	;

	private val key = enumKey(RECORD_PREFIX, name)

	operator fun invoke(vararg arguments: Any): Component = Component.translatable(key, *arguments)

	companion object {
		fun record(row: Any): Component = when (row) {
			is Component -> row
			is DepartmentRecord -> ITEM(row.id.toString(), DEPARTMENT(row.name))
			is PositionRecord -> ITEM(row.id.toString(), POSITION(row.name))
			is AssignmentRecord -> ITEM(row.id.toString(), ASSIGNMENT(row.playerId.toString(), row.positionId.orElse(null)?.toString().orEmpty()))
			is RoleDefinition -> ROLE(row.key.path.substringAfterLast('/'), row.permissions.joinToString())
			is RoleBinding -> ITEM(row.id.toString(), GRANT(row.playerId.toString(), row.role.path.substringAfterLast('/'), row.scope, expiry(row.expiresAt)))
			is TeamGrant -> ITEM(row.id.toString(), GRANT(row.playerId.toString(), row.permission.toString(), row.scope, expiry(row.expiresAt)))
			is GroupLink -> DETAIL((if (row.active) GROUP else APPLICATION)(), row.parent.value.toString(), row.child.value.toString())
			is AllianceMember -> DETAIL(row.alliance.toString(), row.teamId.value.toString(), valueLabel(if (row.active) MembershipStatus.ACTIVE else ApprovalStatus.PENDING))
			is AuditRecord -> AUDIT(row.action.toString(), valueLabel(row.result), row.reason, row.actorId.toString(), row.at)
			else -> Component.literal(row.toString().take(320))
		}

		private fun expiry(time: Long) = if (time == 0L) PERMANENT() else Component.literal(time.toString())
	}
}
