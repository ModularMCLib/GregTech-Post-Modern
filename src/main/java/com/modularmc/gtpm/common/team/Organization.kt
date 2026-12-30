package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Optional
import java.util.UUID

@field:TransVariants(
	keyPrefix = TEAM_ACTION,
	value = [
		Variant("department", "Department", [Translation(ZH_CN, "新建部门")]),
		Variant("move", "Move", [Translation(ZH_CN, "移动部门")]),
		Variant("position", "Position", [Translation(ZH_CN, "新建岗位")]),
		Variant("assign", "Assign position", [Translation(ZH_CN, "任职")]),
		Variant("project", "Project", [Translation(ZH_CN, "新建项目")]),
		Variant("participate", "Participate", [Translation(ZH_CN, "加入项目")]),
		Variant("retire", "Retire", [Translation(ZH_CN, "撤销组织项")]),
	],
)
internal val organizationActions = setOf("department", "move", "position", "assign", "project", "participate", "retire", "organization")

@field:TransVariants(
	keyPrefix = TEAM_ACTION,
	value = [
		Variant("grant", "Grant", [Translation(ZH_CN, "授权")]),
		Variant("role", "Create role", [Translation(ZH_CN, "创建角色")]),
		Variant("appoint", "Assign role", [Translation(ZH_CN, "分配角色")]),
		Variant("policy", "Part-time rights", [Translation(ZH_CN, "兼职权限")]),
		Variant("revoke", "Revoke", [Translation(ZH_CN, "撤销授权")]),
		Variant("benefit", "Benefit", [Translation(ZH_CN, "兼职待遇")]),
	],
)
internal val accessActions = setOf("grant", "role", "appoint", "policy", "revoke", "grants", "benefit")

internal fun TeamDirectory.organization(actor: UUID, team: TeamRecord, action: String, input: String): TeamResult<*> = with(data) {
	val id = team.id
	if (action == "organization") {
		if (roster.active(actor, id) == null) return failure(ACCESS_DENIED)
		return TeamResult.Success(
			departments.values.filter { it.teamId == id } +
				positions.values.filter { it.teamId == id } + assignments.values.filter { it.teamId == id } +
				projects.filterValues { it == id }.keys.map { TeamText.ITEM(it.toString(), TeamText.PROJECT(projectNames[it].orEmpty())) },
			team.revision,
		)
	}
	if (!can(actor, team, "organization/manage")) return failure(ACCESS_DENIED)
	val args = input.split(' ', limit = 2)
	val first = args[0].uuidOrNull()
	val second = args.getOrNull(1)
	val ref = UUID.randomUUID()
	when (action) {
		"department", "move" -> {
			val moving = action == "move"
			val old = if (moving) departments[first]?.takeIf { it.teamId == id } ?: return failure(INVALID_ARGUMENT) else null
			val parentText = if (moving) second ?: return failure(INVALID_ARGUMENT) else args[0]
			val parent = if (parentText == "-") null else parentText.uuidOrNull() ?: return failure(INVALID_ARGUMENT)
			val name = old?.name ?: second?.takeIf(::validName) ?: return failure(INVALID_NAME)
			val seen = ObjectOpenHashSet<UUID>()
			var cursor = parent
			while (cursor != null) {
				if (!seen.add(cursor) || cursor == old?.id) return failure(CONFLICT)
				val node = departments[cursor]?.takeIf { it.teamId == id } ?: return failure(INVALID_ARGUMENT)
				cursor = node.parentId.orElse(null)
			}
			val node = DepartmentRecord(old?.id ?: ref, id, name, Optional.ofNullable(parent), (old?.revision ?: 0) + 1)
			number("DEP", node.id)
			departments[node.id] = node
		}

		"position" -> {
			if (args[0] != "-" && (first == null || departments[first]?.teamId != id)) return failure(INVALID_ARGUMENT)
			val name = second?.takeIf(::validName) ?: return failure(INVALID_NAME)
			number("POS", ref)
			positions[ref] = PositionRecord(ref, id, Optional.ofNullable(first), name, emptyList(), 1)
		}

		"assign", "participate" -> {
			val player = first ?: return failure(INVALID_ARGUMENT)
			if (roster.active(player, id) == null) return failure(NOT_MEMBER)
			val target = second?.uuidOrNull() ?: return failure(INVALID_ARGUMENT)
			if (action == "assign") {
				val post = positions[target]?.takeIf { it.teamId == id } ?: return failure(INVALID_ARGUMENT)
				if (assignments.values.any { (val playerId, val positionId, val active) -> playerId == player && positionId.orElse(null) == target && active }) return failure(CONFLICT)
				assignments[ref] = AssignmentRecord(ref, id, player, Optional.of(target), post.departmentId, true, 1)
			} else {
				if (projects[target] != id) return failure(INVALID_ARGUMENT)
				participants.getOrPut(target) { ObjectOpenHashSet() }.add(player)
			}
		}

		"project" -> {
			if (!validName(input)) return failure(INVALID_NAME)
			projects[ref] = id
			projectNames[ref] = input
		}

		"retire" -> {
			val key = first ?: return failure(INVALID_ARGUMENT)
			when {
				projects[key] == id -> {
					val player = second?.uuidOrNull()
					if (second != null) {
						if (player == null) return failure(INVALID_ARGUMENT)
						participants[key]?.remove(player)
					} else {
						if (researchScope[id] == key) return failure(CONFLICT)
						projects.remove(key)
						projectNames.remove(key)
						participants.remove(key)
					}
				}

				assignments[key]?.teamId == id -> assignments.remove(key)

				positions[key]?.teamId == id -> {
					if (assignments.values.any { it.positionId.orElse(null) == key } || researchScope[id] == key) return failure(CONFLICT)
					positions.remove(key)
				}

				departments[key]?.teamId == id -> {
					if (departments.values.any { it.parentId.orElse(null) == key } || positions.values.any { it.departmentId.orElse(null) == key }) return failure(CONFLICT)
					departments.remove(key)
				}

				else -> return failure(INVALID_ARGUMENT)
			}
		}

		else -> return failure(UNKNOWN_OPERATION)
	}
	val target = if (action in listOf("move", "retire", "participate")) first!! else ref
	changed(actor, team, "organization/$action", "$target $input", target)
}

internal fun TeamDirectory.authorization(actor: UUID, team: TeamRecord, action: String, input: String, request: UUID): TeamResult<*> = with(data) {
	val id = team.id
	if (team.leader.orElse(null) != actor) return failure(LEADER_REQUIRED)
	val args = input.split(' ')
	val first = args[0]
	val second = args.getOrNull(1)
	val player = first.uuidOrNull()
	when (action) {
		"grants" -> return TeamResult.Success(
			grants.values.filter { it.teamId == id } +
				roleBindings.values.filter { it.teamId == id } + roles.values.filter { it.key.path.startsWith("role/${id.value}/") },
			team.revision,
		)

		"policy" -> {
			val use = first.toBooleanStrictOrNull() ?: return failure(INVALID_ARGUMENT)
			val dismantle = second?.toBooleanStrictOrNull() ?: return failure(INVALID_ARGUMENT)
			return changed(actor, team.copy(partTimeCanUseMachines = use, partTimeCanBreakMachines = dismantle), "access/policy", input)
		}

		"benefit" -> {
			val key = parsePermissionKey(first) ?: return failure(INVALID_ARGUMENT)
			benefits["${id.asString()}|$key"] = second?.toBooleanStrictOrNull() ?: return failure(INVALID_ARGUMENT)
		}

		"revoke" -> when {
			player != null && grants[player]?.teamId == id -> grants.remove(player)

			player != null && roleBindings[player]?.teamId == id -> roleBindings.remove(player)

			else -> {
				val roleKey = ResourceLocation.tryParse("gtpm:role/${id.value}/$first")?.takeIf { it in roles }
					?: return failure(INVALID_ARGUMENT)
				if (roleBindings.values.any { it.teamId == id && it.role == roleKey }) return failure(CONFLICT)
				roles.remove(roleKey)
			}
		}

		"role" -> {
			if (first.isBlank()) return failure(INVALID_ARGUMENT)
			val key = ResourceLocation.tryParse("gtpm:role/${id.value}/$first") ?: return failure(INVALID_ARGUMENT)
			val permissions = second?.split(',')?.map { parsePermissionKey(it) ?: return failure(INVALID_ARGUMENT) }
				?: return failure(INVALID_ARGUMENT)
			if (permissions.isEmpty() || key in roles) return failure(CONFLICT)
			roles[key] = RoleDefinition(key, permissions, false)
		}

		"grant", "appoint" -> {
			if (player == null || second == null) return failure(INVALID_ARGUMENT)
			val scope = args.getOrElse(2) { "*" }
			val expiry = args.getOrElse(3) { "0" }.toLongOrNull() ?: return failure(INVALID_ARGUMENT)
			if ((expiry != 0L && expiry <= now()) || scope.isBlank()) return failure(INVALID_ARGUMENT)
			if (action == "grant") {
				val key = parsePermissionKey(second) ?: return failure(INVALID_ARGUMENT)
				if (roster.active(player, id) == null && (scope == "*" || !key.path.startsWith("machine/"))) return failure(NOT_MEMBER)
				number("GR", request)
				grants[request] = TeamGrant(request, id, player, key, expiry, true, scope)
			} else {
				if (roster.active(player, id) == null) return failure(NOT_MEMBER)
				val role = ResourceLocation.tryParse("gtpm:role/${id.value}/$second") ?: return failure(INVALID_ARGUMENT)
				if (role !in roles) return failure(INVALID_ARGUMENT)
				roleBindings[request] = RoleBinding(request, id, player, role, scope, expiry, true)
			}
		}

		else -> return failure(UNKNOWN_OPERATION)
	}
	changed(actor, team, "access/$action", "$request $input", request)
}

internal fun parsePermissionKey(raw: String): ResourceLocation? {
	if (raw.isBlank() || ':' !in raw) return null
	val key = ResourceLocation.tryParse(raw) ?: return null
	if (key.path.isEmpty()) return null
	if (key.namespace != GTPM.MOD_ID && key !in TeamExtensions.permissions) return null
	return key
}
