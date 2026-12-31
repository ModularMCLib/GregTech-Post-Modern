package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.enumKey

import net.minecraft.network.chat.Component

internal fun valueLabel(name: String): Component = Component.translatableWithFallback(enumKey(TEAM_VALUE, name), name)
internal fun valueLabel(entry: Enum<*>): Component = valueLabel(entry.name)

private const val RECORD_PREFIX = "gtpm.tooltip.team.record"

@TransPrefix(namePrefix = RECORD_PREFIX)
internal enum class TeamText {
	@EnumEnUS("%s · %s · revision %s")
	@EnumZhCN("%s · %s · 版本 %s")
	TEAM,

	@EnumEnUS("%s · %s")
	@EnumZhCN("%s · %s")
	MEMBER,

	@EnumEnUS("%s · %s · %s")
	@EnumZhCN("%s · %s · %s")
	INVITATION,

	@EnumEnUS("%s · %s · %s")
	@EnumZhCN("%s · %s · %s")
	ASSET,

	@EnumEnUS("%s · %s")
	@EnumZhCN("%s · %s")
	ITEM,

	@EnumEnUS("%s   %s")
	@EnumZhCN("%s   %s")
	ACCESS,

	@EnumEnUS("%s   %s   %s")
	@EnumZhCN("%s   %s   %s")
	DETAIL,

	@EnumEnUS("%s   %s   #%s")
	@EnumZhCN("%s   %s   #%s")
	STATUS,

	@EnumEnUS("Assignment  %s  %s")
	@EnumZhCN("任职  %s  %s")
	ASSIGNMENT,

	@EnumEnUS("Department  %s")
	@EnumZhCN("部门  %s")
	DEPARTMENT,

	@EnumEnUS("Role  %s  %s")
	@EnumZhCN("角色  %s  %s")
	ROLE,

	@EnumEnUS("%s · %s · scope %s · expires %s")
	@EnumZhCN("%s · %s · 范围 %s · 到期 %s")
	GRANT,

	@EnumEnUS("Contribute quest progress")
	@EnumZhCN("贡献任务进度")
	QUEST_CONTRIBUTE,

	@EnumEnUS("Never")
	@EnumZhCN("永久")
	PERMANENT,

	@EnumEnUS("%s · %s · %s · %s · %s")
	@EnumZhCN("%s · %s · %s · %s · %s")
	AUDIT,

	@EnumEnUS("Position  %s")
	@EnumZhCN("岗位  %s")
	POSITION,

	@EnumEnUS("Project  %s")
	@EnumZhCN("项目  %s")
	PROJECT,

	@EnumEnUS("Application")
	@EnumZhCN("申请")
	APPLICATION,

	@EnumEnUS("Invitation")
	@EnumZhCN("邀请")
	INVITED,

	@EnumEnUS("Allowed")
	@EnumZhCN("允许")
	ALLOW,

	@EnumEnUS("Restricted")
	@EnumZhCN("受限")
	DENY,

	@EnumEnUS("Loaded")
	@EnumZhCN("已加载")
	ONLINE,

	@EnumEnUS("Unloaded")
	@EnumZhCN("未加载")
	OFFLINE,

	@EnumEnUS("Group")
	@EnumZhCN("集团")
	GROUP,

	@EnumEnUS("Team leader")
	@EnumZhCN("队长")
	LEADER,

	@EnumEnUS("Team  %s")
	@EnumZhCN("团队  %s")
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
