package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

internal fun valueLabel(name: String): Component = Component.translatableWithFallback("$TEAM_VALUE.${name.lowercase()}", name)
internal fun valueLabel(entry: Enum<*>): Component = valueLabel(entry.name)

private const val RECORD_PREFIX = "gtpm.tooltip.team.record"

@TransVariants(
	keyPrefix = RECORD_PREFIX,
	value = [
		Variant("team", "%s · %s · revision %s", [Translation(ZH_CN, "%s · %s · 版本 %s")]),
		Variant("member", "%s · %s", [Translation(ZH_CN, "%s · %s")]),
		Variant("invitation", "%s · %s · %s", [Translation(ZH_CN, "%s · %s · %s")]),
		Variant("asset", "%s · %s · %s", [Translation(ZH_CN, "%s · %s · %s")]),
		Variant("item", "%s · %s", [Translation(ZH_CN, "%s · %s")]),
		Variant("access", "%s   %s", [Translation(ZH_CN, "%s   %s")]),
		Variant("detail", "%s   %s   %s", [Translation(ZH_CN, "%s   %s   %s")]),
		Variant("status", "%s   %s   #%s", [Translation(ZH_CN, "%s   %s   #%s")]),
		Variant("assignment", "Assignment  %s  %s", [Translation(ZH_CN, "任职  %s  %s")]),
		Variant("department", "Department  %s", [Translation(ZH_CN, "部门  %s")]),
		Variant("role", "Role  %s  %s", [Translation(ZH_CN, "角色  %s  %s")]),
		Variant("grant", "%s · %s · scope %s · expires %s", [Translation(ZH_CN, "%s · %s · 范围 %s · 到期 %s")]),
		Variant("permanent", "Never", [Translation(ZH_CN, "永久")]),
		Variant("audit", "%s · %s · %s · %s · %s", [Translation(ZH_CN, "%s · %s · %s · %s · %s")]),
		Variant("position", "Position  %s", [Translation(ZH_CN, "岗位  %s")]),
		Variant("project", "Project  %s", [Translation(ZH_CN, "项目  %s")]),
		Variant("application", "Application", [Translation(ZH_CN, "申请")]),
		Variant("invited", "Invitation", [Translation(ZH_CN, "邀请")]),
		Variant("allow", "Allowed", [Translation(ZH_CN, "允许")]),
		Variant("deny", "Restricted", [Translation(ZH_CN, "受限")]),
		Variant("online", "Loaded", [Translation(ZH_CN, "已加载")]),
		Variant("offline", "Unloaded", [Translation(ZH_CN, "未加载")]),
		Variant("group", "Group", [Translation(ZH_CN, "集团")]),
		Variant("leader", "Team leader", [Translation(ZH_CN, "队长")]),
		Variant("name", "Team  %s", [Translation(ZH_CN, "团队  %s")]),
	],
)
internal enum class TeamText {
	TEAM,
	MEMBER,
	INVITATION,
	ASSET,
	ITEM,
	ACCESS,
	DETAIL,
	STATUS,
	ASSIGNMENT,
	DEPARTMENT,
	ROLE,
	GRANT,
	PERMANENT,
	AUDIT,
	POSITION,
	PROJECT,
	APPLICATION,
	INVITED,
	ALLOW,
	DENY,
	ONLINE,
	OFFLINE,
	GROUP,
	LEADER,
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
