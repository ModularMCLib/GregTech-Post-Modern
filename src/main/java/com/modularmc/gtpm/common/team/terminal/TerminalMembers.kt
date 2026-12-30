package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

private val clock = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC)
private val shortClock = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC)
private val utcClock = DateTimeFormatter.ofPattern("HH:mm 'UTC'").withZone(ZoneOffset.UTC)

internal fun timeLabel(millis: Long): String = clock.format(Instant.ofEpochMilli(millis))
internal fun shortTimeLabel(millis: Long): String = shortClock.format(Instant.ofEpochMilli(millis))
internal fun utcTimeLabel(millis: Long): String = utcClock.format(Instant.ofEpochMilli(millis))

internal fun TeamDirectory.invitationRow(actor: UUID, team: TeamRecord, invitation: InvitationRecord, server: MinecraftServer): Row {
	(val playerId, val inviterId, val requestedKind, val expiresAt) = invitation
	val application = inviterId == playerId
	val mayAnswer = if (application) can(actor, team, "members/invite") else playerId == actor
	val row = Row(
		invitation.id.toString(),
		Component.literal(server.playerName(playerId)),
		type = RowType.INVITATION,
		subtitle = if (application) TeamText.APPLICATION() else TeamText.INVITED(),
		state = valueLabel(requestedKind),
		icon = playerId.toString(),
	)
	if (!application) row.details.add(RecordLabel.BY(server.playerName(inviterId)))
	row.details.add(RecordLabel.UNTIL(timeLabel(expiresAt)))
	val conflict = playerId == actor && requestedKind == MembershipKind.PRIMARY && roster.primary(actor) != null
	if (conflict) row.details.add(RecordLabel.CONFLICT())
	if (actor == inviterId) {
		row.actions.add("withdraw")
	} else if (mayAnswer) {
		row.actions.add("decline")
		if (!conflict && team.joinPolicy != JoinPolicy.CLOSED && !(application && team.joinPolicy == JoinPolicy.INVITE_ONLY)) row.actions.add("accept")
	}
	return row
}

internal fun TeamDirectory.people(actor: UUID, team: TeamRecord, server: MinecraftServer): Page {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val canInvite = can(actor, team, "members/invite")
	val invite = team.joinPolicy != JoinPolicy.CLOSED && canInvite
	val members = roster.active(actor, id) != null
	val managing = members && can(actor, team, "members/remove")
	val viewer = server.playerList.getPlayer(actor)
	val hasRoles = leader && data.roles.keys.any { it.path.startsWith("role/${id.value}/") }
	val time = now()
	val rows = buildList {
		for (invitation in data.invitations.values) {
			(val teamId, val playerId, val inviterId, val status, val expiresAt) = invitation
			if (teamId != id || status != InvitationStatus.PENDING || expiresAt <= time) continue
			if (playerId != actor && !canInvite && inviterId != actor) continue
			add(invitationRow(actor, team, invitation, server))
		}
		if (members) {
			val posts = data.assignments.values.filter { (val teamId, val active, val playerId) ->
				teamId == id && active && (leader || playerId == actor)
			}.groupBy { it.playerId }
			for ((val membershipId = id, val playerId, val status, val kind) in roster.rows(id)) {
				val active = status == MembershipStatus.ACTIVE
				val isLeader = team.leader.orElse(null) == playerId
				val player = server.playerList.getPlayer(playerId)
				val row = Row(
					playerId.toString(),
					Component.literal(server.playerName(playerId)),
					type = RowType.MEMBER,
					code = data.number("MEM", membershipId),
					subtitle = valueLabel(kind),
					state = when {
						!active -> valueLabel(status)
						isLeader -> TeamText.LEADER()
						else -> RecordLabel.MEMBER()
					},
					icon = playerId.toString(),
					category = kind.name,
					online = viewer != null && player != null && !player.isInvisibleTo(viewer),
				)
				for ((val departmentId, val positionId) in posts[playerId].orEmpty()) {
					departmentId.orElse(null)?.let(data.departments::get)?.let { row.details.add(RecordLabel.DEPARTMENT(it.name)) }
					positionId.orElse(null)?.let(data.positions::get)?.let { row.details.add(RecordLabel.POSITION(it.name)) }
				}
				if (active && leader) {
					if (hasRoles) row.actions.add("appoint")
					if (playerId != actor) {
						row.actions.add("reviewer")
						if (kind == MembershipKind.PRIMARY) row.actions.add("transfer")
					}
				}
				if (managing && !isLeader && actor != playerId && (leader || !(can(playerId, team, "members/remove") || canReview(playerId, team)))) {
					row.actions.addAll(listOf("remove", "ban"))
				}
				if (active && leader) row.actions.add("grant")
				add(row)
			}
		}
	}.sortedWith(compareBy({ it.type != RowType.INVITATION }, { it.icon != actor.toString() }, { it.label.string }, { it.key }))
	val actions = buildList {
		if (invite) add("invite")
		if (leader && data.bans.any { it.startsWith("${team.id.asString()}|") }) add("unban")
	}
	return Page(rows, actions)
}

/** Compute effective grants for visible rows only. Ordinary members cannot inspect another player's grants. */
internal fun TeamDirectory.memberDetails(actor: UUID, team: TeamRecord, row: Row) {
	val target = UUID.fromString(row.key)
	(val joinedAt, val source) = roster.relation(target, team.id) ?: return
	row.details.add(RecordLabel.SINCE(timeLabel(joinedAt)))
	if (actor != target && team.leader.orElse(null) != actor) return
	row.details.add(RecordLabel.SOURCE(if (source == TeamId.NATIVE_PROVIDER) RecordLabel.INDEPENDENT() else source.toString()))
	val binding = bindings.current(team.id)
	if (binding != null && binding.provider != source && binding.key in data.verified && team.memberKey(target) !in data.exclusions && data.externalFacts[binding.key]?.get(target)?.startsWith("member/") == true) {
		row.details.add(RecordLabel.SOURCE(binding.provider.toString()))
	}
	if (canReview(target, team)) row.details.add(RecordLabel.REVIEWER_ROLE())
	val time = now()
	for (grant in data.roleBindings.values) {
		(val teamId, val playerId, val role, val scope) = grant
		if (teamId != team.id || playerId != target || !grant.isEffective(time)) continue
		val name = role.path.substringAfterLast('/')
		if (scope == "*" && team.leader.orElse(null) != target) row.state = Component.literal(name)
		if (row.details.size >= 10) break
		row.details.add(RecordLabel.ROLE(TeamText.ITEM(name, scope)))
	}
	row.showPermissions = true
	MachineAction.entries.filterTo(row.permissions) { canPerformMachineAction(target, OwnerRef.Team(team.id), it) }
}
