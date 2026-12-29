package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

internal fun valueLabel(name: String): Component = Component.translatableWithFallback("$TEAM_VALUE.${name.lowercase()}", name)
internal fun valueLabel(entry: Enum<*>): Component = valueLabel(entry.name)

private const val RECORD_PREFIX = "gtpm.tooltip.team.record"

@TransPrefix(valuePrefix = RECORD_PREFIX)
internal enum class TeamText {
	@Variant("team", "%s · %s · revision %s", [Translation(ZH_CN, "%s · %s · 版本 %s")])
	TEAM,

	@Variant("member", "%s · %s", [Translation(ZH_CN, "%s · %s")])
	MEMBER,

	@Variant("invitation", "%s · %s · %s", [Translation(ZH_CN, "%s · %s · %s")])
	INVITATION,

	@Variant("asset", "%s · %s · %s", [Translation(ZH_CN, "%s · %s · %s")])
	ASSET,

	@Variant("item", "%s · %s", [Translation(ZH_CN, "%s · %s")])
	ITEM,

	@Variant("access", "%s   %s", [Translation(ZH_CN, "%s   %s")])
	ACCESS,

	@Variant("detail", "%s   %s   %s", [Translation(ZH_CN, "%s   %s   %s")])
	DETAIL,

	@Variant("status", "%s   %s   #%s", [Translation(ZH_CN, "%s   %s   #%s")])
	STATUS,

	@Variant("assignment", "Assignment  %s  %s", [Translation(ZH_CN, "任职  %s  %s")])
	ASSIGNMENT,

	@Variant("department", "Department  %s", [Translation(ZH_CN, "部门  %s")])
	DEPARTMENT,

	@Variant("role", "Role  %s  %s", [Translation(ZH_CN, "角色  %s  %s")])
	ROLE,

	@Variant("grant", "%s · %s · scope %s · expires %s", [Translation(ZH_CN, "%s · %s · 范围 %s · 到期 %s")])
	GRANT,

	@Variant("permanent", "Never", [Translation(ZH_CN, "永久")])
	PERMANENT,

	@Variant("audit", "%s · %s · %s · %s · %s", [Translation(ZH_CN, "%s · %s · %s · %s · %s")])
	AUDIT,

	@Variant("position", "Position  %s", [Translation(ZH_CN, "岗位  %s")])
	POSITION,

	@Variant("project", "Project  %s", [Translation(ZH_CN, "项目  %s")])
	PROJECT,

	@Variant("application", "Application", [Translation(ZH_CN, "申请")])
	APPLICATION,

	@Variant("invited", "Invitation", [Translation(ZH_CN, "邀请")])
	INVITED,

	@Variant("allow", "Allowed", [Translation(ZH_CN, "允许")])
	ALLOW,

	@Variant("deny", "Restricted", [Translation(ZH_CN, "受限")])
	DENY,

	@Variant("online", "Loaded", [Translation(ZH_CN, "已加载")])
	ONLINE,

	@Variant("offline", "Unloaded", [Translation(ZH_CN, "未加载")])
	OFFLINE,

	@Variant("group", "Group", [Translation(ZH_CN, "集团")])
	GROUP,

	@Variant("leader", "Team leader", [Translation(ZH_CN, "队长")])
	LEADER,

	@Variant("name", "Team  %s", [Translation(ZH_CN, "团队  %s")])
	NAME,
	;

	private val key = "$RECORD_PREFIX.${name.lowercase()}"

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
			is AllianceMember -> DETAIL(row.alliance.toString(), row.teamId.value.toString(), valueLabel(if (row.active) "active" else "pending"))
			is AuditRecord -> AUDIT(row.action.toString(), valueLabel(row.result), row.reason, row.actorId.toString(), row.at)
			else -> Component.literal(row.toString().take(320))
		}

		private fun expiry(time: Long) = if (time == 0L) PERMANENT() else Component.literal(time.toString())
	}
}
