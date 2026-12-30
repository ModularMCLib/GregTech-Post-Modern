package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Locale
import java.util.UUID

internal fun TeamDirectory.structure(actor: UUID, team: TeamRecord, server: MinecraftServer): Page = with(data) {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val manage = can(actor, team, "organization/manage")
	val allDepartments = departments.values.filter { it.teamId == id }
	val children = allDepartments.groupBy { it.parentId.orElse(null) }
	val rows = buildList {
		fun entry(key: UUID, title: String, type: Component, code: String = ""): Row {
			val row = Row(key.toString(), Component.literal(title), code = code, subtitle = type)
			if (manage) row.actions.add("retire")
			add(row)
			return row
		}
		val visited = ObjectOpenHashSet<UUID>()
		val pending = ArrayDeque<Pair<DepartmentRecord, Int>>()
		fun enqueue(parent: UUID?, depth: Int) {
			for (node in children[parent].orEmpty().sortedByDescending { it.name }) pending.addLast(node to depth)
		}
		fun emit(dept: DepartmentRecord, depth: Int) {
			if (!visited.add(dept.id)) return
			(val departmentId = id, val name, val parentId) = dept
			val prefix = if (depth == 0) "" else "  ".repeat(depth.coerceAtMost(10)) + "└ "
			(val details, val actions) = entry(departmentId, prefix + name, RecordLabel.DEPARTMENT_ENTRY(), number("DEP", departmentId))
			parentId.orElse(null)?.let(departments::get)?.let { details.add(TeamText.ITEM(FormLabel.PARENT(), it.name)) }
			if (manage) actions.add("move")
			enqueue(departmentId, depth + 1)
		}
		enqueue(null, 0)
		while (pending.isNotEmpty()) {
			val [dept, depth] = pending.removeLast()
			emit(dept, depth)
		}
		for (orphan in allDepartments.sortedBy { it.name }) {
			if (orphan.id !in visited) emit(orphan, 0)
		}
		for ((val positionId = id, val departmentId, val name) in positions.values.filter { it.teamId == id }.sortedBy { it.name }) {
			val row = entry(positionId, name, RecordLabel.POSITION_ENTRY(), number("POS", positionId))
			departmentId.orElse(null)?.let(departments::get)?.let { row.details.add(RecordLabel.DEPARTMENT(it.name)) }
		}
		for ((val assignmentId = id, val teamId, val playerId, val positionId, val departmentId, val active) in assignments.values) {
			if (teamId != id || !active || (!leader && !manage && playerId != actor)) continue
			val row = entry(assignmentId, server.playerName(playerId), RecordLabel.ASSIGNMENT_ENTRY())
			positionId.orElse(null)?.let(positions::get)?.let { row.state = Component.literal(it.name) }
			departmentId.orElse(null)?.let(departments::get)?.let { row.details.add(RecordLabel.DEPARTMENT(it.name)) }
		}
		for (project in projects.filterValues { it == id }.keys.sortedBy { projectNames[it].orEmpty() }) {
			val row = entry(project, projectNames[project].orEmpty(), RecordLabel.PROJECT_ENTRY())
			row.category = "project"
			val members = participants[project].orEmpty()
			row.details.add(RecordLabel.PARTICIPANTS(members.size))
			for (player in members.take(32)) row.details.add(Component.literal(server.playerName(player)))
		}
	}
	val commands = buildList {
		if (manage) {
			addAll(listOf("department", "position", "project"))
			if (positions.values.any { it.teamId == id }) add("assign")
			if (projects.containsValue(id)) add("participate")
		}
	}
	Page(rows, commands)
}

internal fun TeamDirectory.access(actor: UUID, team: TeamRecord, server: MinecraftServer): Page = with(data) {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val prefix = "role/${id.value}/"
	val parents = ancestry(id)
	val defined = if (leader) roles.values.filter { it.key.path.startsWith(prefix) } else emptyList()
	val rows = buildList {
		for (action in MachineAction.entries) {
			val permission = GTPM.id("machine/${action.name.lowercase(Locale.ROOT)}")
			val allowed = canPerformMachineAction(actor, OwnerRef.Team(id), action)
			val row = Row(permission.toString(), valueLabel(action), subtitle = Component.literal(permission.path), state = if (allowed) TeamText.ALLOW() else TeamText.DENY())
			val source = parents.firstOrNull { "${it.asString()}|$permission" in rules }
			if (source != null) {
				row.details.add(RecordLabel.POLICY_SOURCE(teams.getValue(source).name))
				row.details.add(RecordLabel.RULE(rule(id, permission).label()))
			}
			add(row)
		}
		if (!leader) return@buildList
		for ((val key, val permissions) in defined) {
			val row = Row(key.toString(), Component.literal(key.path.removePrefix(prefix)), subtitle = FormLabel.ROLE())
			permissions.mapTo(row.details) { permissionLabel(it.toString()) }
			add(row)
		}
		fun binding(key: UUID, player: UUID, label: String, scope: String, expiry: Long, code: String = "") {
			val row = Row(key.toString(), Component.literal(server.playerName(player)), code = code, subtitle = Component.literal(label))
			row.details.add(RecordLabel.SCOPE(scope))
			row.details.add(RecordLabel.UNTIL(if (expiry == 0L) TeamText.PERMANENT() else timeLabel(expiry)))
			if (expiry != 0L && expiry <= now()) row.state = valueLabel(ApprovalStatus.EXPIRED)
			row.actions.add("revoke")
			add(row)
		}
		for ((val bindingId = id, val teamId, val playerId, val role, val scope, val expiresAt) in roleBindings.values) {
			if (teamId == id) binding(bindingId, playerId, role.path.removePrefix(prefix), scope, expiresAt)
		}
		for ((val grantId = id, val teamId, val playerId, val permission, val expiresAt, val scope) in grants.values) {
			if (teamId == id) binding(grantId, playerId, permission.toString(), scope, expiresAt, number("GR", grantId))
		}
	}
	val actions = buildList {
		if (leader) {
			addAll(listOf("grant", "role", "policy", "benefit"))
			if (defined.isNotEmpty()) add("appoint")
		}
	}
	Page(rows, actions)
}

internal fun Rule.label() = when (this) {
	Rule.ALLOW -> TeamText.ALLOW()
	Rule.DENY -> TeamText.DENY()
	Rule.REVIEW -> valueLabel(JoinPolicy.APPROVAL)
	Rule.INHERIT -> FormLabel.INHERIT()
}
