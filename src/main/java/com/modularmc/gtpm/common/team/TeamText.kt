package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

internal fun valueLabel(name: String): Component = Component.translatableWithFallback("$TEAM_VALUE.${name.uppercase()}", name)
internal fun valueLabel(entry: Enum<*>): Component = Component.translatableWithFallback("$TEAM_VALUE.${entry.name}", entry.name)

private const val RECORD_PREFIX = "gtpm.tooltip.team.record"

@TransPrefix(namePrefix = RECORD_PREFIX)
internal enum class TeamText {
	@Trans(source = "%s · %s · revision %s", translations = [Translation(ZH_CN, "%s · %s · 版本 %s")])
	TEAM,

	@Trans(source = "%s · %s", translations = [Translation(ZH_CN, "%s · %s")])
	MEMBER,

	@Trans(source = "%s · %s · %s", translations = [Translation(ZH_CN, "%s · %s · %s")])
	INVITATION,

	@Trans(source = "%s · %s · %s", translations = [Translation(ZH_CN, "%s · %s · %s")])
	ASSET,

	@Trans(source = "%s · %s", translations = [Translation(ZH_CN, "%s · %s")])
	ITEM,

	@Trans(source = "%s   %s", translations = [Translation(ZH_CN, "%s   %s")])
	ACCESS,

	@Trans(source = "%s   %s   %s", translations = [Translation(ZH_CN, "%s   %s   %s")])
	DETAIL,

	@Trans(source = "%s   %s   #%s", translations = [Translation(ZH_CN, "%s   %s   #%s")])
	STATUS,

	@Trans(source = "Assignment  %s  %s", translations = [Translation(ZH_CN, "任职  %s  %s")])
	ASSIGNMENT,

	@Trans(source = "Department  %s", translations = [Translation(ZH_CN, "部门  %s")])
	DEPARTMENT,

	@Trans(source = "Role  %s  %s", translations = [Translation(ZH_CN, "角色  %s  %s")])
	ROLE,

	@Trans(source = "%s · %s · scope %s · expires %s", translations = [Translation(ZH_CN, "%s · %s · 范围 %s · 到期 %s")])
	GRANT,

	@Trans(source = "Never", translations = [Translation(ZH_CN, "永久")])
	PERMANENT,

	@Trans(source = "%s · %s · %s · %s · %s", translations = [Translation(ZH_CN, "%s · %s · %s · %s · %s")])
	AUDIT,

	@Trans(source = "Position  %s", translations = [Translation(ZH_CN, "岗位  %s")])
	POSITION,

	@Trans(source = "Project  %s", translations = [Translation(ZH_CN, "项目  %s")])
	PROJECT,

	@Trans(source = "Application", translations = [Translation(ZH_CN, "申请")])
	APPLICATION,

	@Trans(source = "Invitation", translations = [Translation(ZH_CN, "邀请")])
	INVITED,

	@Trans(source = "Allowed", translations = [Translation(ZH_CN, "允许")])
	ALLOW,

	@Trans(source = "Restricted", translations = [Translation(ZH_CN, "受限")])
	DENY,

	@Trans(source = "Loaded", translations = [Translation(ZH_CN, "已加载")])
	ONLINE,

	@Trans(source = "Unloaded", translations = [Translation(ZH_CN, "未加载")])
	OFFLINE,

	@Trans(source = "Group", translations = [Translation(ZH_CN, "集团")])
	GROUP,

	@Trans(source = "Team leader", translations = [Translation(ZH_CN, "队长")])
	LEADER,

	@Trans(source = "Team  %s", translations = [Translation(ZH_CN, "团队  %s")])
	NAME,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$RECORD_PREFIX.$name", *arguments)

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
