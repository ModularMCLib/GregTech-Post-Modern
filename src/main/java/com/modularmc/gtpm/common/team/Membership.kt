package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Optional
import java.util.UUID

/** One live relation per player and team. Historical rows never participate in access checks. */
internal class Roster(private val data: TeamSavedData, isolated: Set<TeamId>) {
	private val players = Object2ObjectOpenHashMap<UUID, Object2ObjectOpenHashMap<TeamId, UUID>>()
	private val teams = Object2ObjectOpenHashMap<TeamId, ObjectOpenHashSet<UUID>>()

	init {
		data.memberships.values.filter { (val teamId, val status) ->
			status != MembershipStatus.ENDED && teamId !in isolated && data.teams[teamId]?.status == TeamStatus.ACTIVE
		}.forEach(::index)
	}

	private fun index(row: MembershipRecord) {
		check(row.teamId in data.teams)
		val ids = players.getOrPut(row.playerId) { Object2ObjectOpenHashMap() }
		check(row.kind != MembershipKind.PRIMARY || primary(row.playerId) == null)
		check(ids.putIfAbsent(row.teamId, row.id) == null)
		teams.getOrPut(row.teamId) { ObjectOpenHashSet() }.add(row.id)
	}

	fun relation(player: UUID, team: TeamId) = players[player]?.get(team)?.let(data.memberships::get)
	fun rows(team: TeamId) = teams[team].orEmpty().map(data.memberships::getValue)
	fun size(team: TeamId) = teams[team].orEmpty().size
	fun primary(player: UUID) = players[player]?.values?.firstNotNullOfOrNull {
		(val teamId, val kind) = data.memberships.getValue(it)
		if (kind == MembershipKind.PRIMARY) teamId else null
	}

	fun active(player: UUID, team: TeamId) = relation(player, team)?.takeIf {
		it.status == MembershipStatus.ACTIVE && data.teams[team]?.status == TeamStatus.ACTIVE
	}

	fun memberships(player: UUID) = players[player]?.keys.orEmpty().mapNotNull { active(player, it) }

	fun add(row: MembershipRecord) {
		index(row)
		data.memberships[row.id] = row
		data.number("MEM", row.id)
		if (row.kind == MembershipKind.PRIMARY) select(row.playerId, OwnerRef.Team(row.teamId))
	}

	fun select(player: UUID, owner: OwnerRef): WorkContextRecord {
		val next = WorkContextRecord(player, owner, (data.workContexts[player]?.revision ?: 0) + 1)
		data.workContexts[player] = next
		return next
	}

	fun clearSelection(row: MembershipRecord) {
		if (data.workContexts[row.playerId]?.owner == OwnerRef.Team(row.teamId)) {
			select(row.playerId, OwnerRef.Player(row.playerId))
		}
	}

	fun end(row: MembershipRecord) = with(data) {
		memberships[row.id] = row.end(System.currentTimeMillis())
		players[row.playerId]?.remove(row.teamId)
		this@Roster.teams[row.teamId]?.remove(row.id)
		clearSelection(row)
		reviewers.remove("${row.teamId.asString()}|${row.playerId}")
		projects.forEach { [project, owner] -> if (owner == row.teamId) participants[project]?.remove(row.playerId) }
		votes.forEach { [id, voters] ->
			val request = approvals[id]
			if (request?.teamId == row.teamId && request.status == ApprovalStatus.PENDING) voters.remove(row.playerId)
		}
		roleBindings.values.removeIf { (val teamId, val playerId) -> teamId == row.teamId && playerId == row.playerId }
		assignments.values.removeIf { (val teamId, val playerId) -> teamId == row.teamId && playerId == row.playerId }
		grants.values.removeIf { (val teamId, val playerId) -> teamId == row.teamId && playerId == row.playerId }
		extensionFields.keys.removeIf { it.endsWith("|${DataScope.MEMBER}|${row.id}") }
	}
}

internal fun TeamDirectory.create(actor: UUID, name: String): TeamResult<TeamRecord> {
	if (!validName(name)) return failure(INVALID_NAME)
	if (nameInUse(name)) return failure(NAME_ALREADY_USED)
	if (roster.primary(actor) != null) return failure(PRIMARY_ALREADY_ASSIGNED)
	val team = TeamRecord.create(TeamId.nativeTeam(UUID.randomUUID()), name, actor, now())
	data.teams[team.id] = team
	data.number("ORG", team.id.asString())
	roster.add(MembershipRecord.active(actor, team.id, MembershipKind.PRIMARY, now()))
	return changed(actor, team, "team/create", name)
}

internal fun TeamDirectory.applyOrInvite(actor: UUID, team: TeamRecord, player: UUID, kind: MembershipKind): TeamResult<*> {
	val applying = player == actor
	if (team.joinPolicy == JoinPolicy.CLOSED || (applying && team.joinPolicy == JoinPolicy.INVITE_ONLY)) return failure(ACCESS_DENIED)
	if (!applying && !can(actor, team, "members/invite")) return failure(ACCESS_DENIED)
	if (roster.relation(player, team.id) != null) return failure(ALREADY_MEMBER)
	if (blocked(team.id, player)) return failure(ACCESS_DENIED)
	if (applying && kind == MembershipKind.PRIMARY && roster.primary(player) != null) return failure(PRIMARY_ALREADY_ASSIGNED)
	if (applying && team.joinPolicy == JoinPolicy.OPEN) return admit(actor, team, player, kind)
	val previous = data.invitations.values.firstOrNull { (val teamId, val playerId, val inviterId, val expiresAt, val status) ->
		teamId == team.id && playerId == player && (playerId == inviterId) == applying &&
			status == InvitationStatus.PENDING && expiresAt > now()
	}
	if (previous != null) return if (previous.requestedKind == kind) TeamResult.Success(previous.id, team.revision) else failure(ALREADY_MEMBER)
	val invite = InvitationRecord(UUID.randomUUID(), team.id, player, kind, actor, now(), now() + 7 * 86400000L)
	data.invitations[invite.id] = invite
	return changed(actor, team, if (applying) "member/apply" else "member/invite", invite.id.toString(), invite.id)
}

internal fun TeamDirectory.answer(actor: UUID, id: UUID, accept: Boolean, expectWithdraw: Boolean? = null): TeamResult<*> {
	val row = data.invitations[id] ?: return failure(INVITE_NOT_FOUND)
	if (row.teamId in isolated) return failure(TEAM_NOT_FOUND)
	val team = data.teams[row.teamId] ?: return failure(TEAM_NOT_FOUND)
	val application = row.inviterId == row.playerId
	val withdraw = actor == row.inviterId && !accept
	if (expectWithdraw != null && withdraw != expectWithdraw) return failure(INVITE_NOT_FOUND)
	if (!withdraw && !(if (application) actor != row.playerId && can(actor, team, "members/invite") else actor == row.playerId)) {
		return failure(INVITE_NOT_FOUND)
	}
	if (row.status != InvitationStatus.PENDING) return failure(INVITE_REVOKED)
	if (row.expiresAt <= now()) {
		data.invitations[id] = row.withStatus(InvitationStatus.EXPIRED)
		return failure(INVITE_EXPIRED)
	}
	if (!accept) {
		data.invitations[id] = row.withStatus(if (withdraw) InvitationStatus.REVOKED else InvitationStatus.DECLINED)
		return changed(actor, team, if (withdraw) "member/revoke" else "member/decline", id.toString())
	}
	if (team.status != TeamStatus.ACTIVE || team.joinPolicy == JoinPolicy.CLOSED ||
		(application && team.joinPolicy == JoinPolicy.INVITE_ONLY) || (!application && !can(row.inviterId, team, "members/invite"))
	) {
		return failure(ACCESS_DENIED)
	}
	return admit(actor, team, row.playerId, row.requestedKind).also {
		if (it is TeamResult.Success) data.invitations[id] = row.withStatus(InvitationStatus.ACCEPTED)
	}
}

private fun TeamDirectory.admit(actor: UUID, team: TeamRecord, player: UUID, kind: MembershipKind): TeamResult<*> {
	if (blocked(team.id, player)) return failure(ACCESS_DENIED)
	if (roster.relation(player, team.id) != null) return failure(ALREADY_MEMBER)
	if (kind == MembershipKind.PRIMARY && roster.primary(player) != null) return failure(PRIMARY_ALREADY_ASSIGNED)
	val member = MembershipRecord.active(player, team.id, kind, now())
	roster.add(member)
	val memberKey = team.memberKey(player)
	data.exclusions.remove(memberKey)
	data.exclusions.remove("$memberKey|kicked")
	data.invitations.replaceAll { _, it ->
		if (it.teamId == team.id && it.playerId == player && it.status == InvitationStatus.PENDING) it.withStatus(InvitationStatus.REVOKED) else it
	}
	return changed(actor, team, "member/join", "$player $kind", member)
}

internal fun TeamDirectory.leave(actor: UUID, team: TeamRecord, player: UUID, ban: Boolean): TeamResult<*> {
	if ((actor != player || ban) && !can(actor, team, "members/remove")) return failure(ACCESS_DENIED)
	if (team.leader.orElse(null) == player) return failure(LEADER_CANNOT_LEAVE)
	val member = roster.relation(player, team.id)
	if (member == null && !ban) return failure(NOT_MEMBER)
	if (actor != team.leader.orElse(null) && player != actor && (can(player, team, "members/remove") || canReview(player, team))) return failure(ACCESS_DENIED)
	if (member != null) roster.end(member)
	val key = team.memberKey(player)
	if (ban) data.bans.add(key)
	data.exclusions.add(if (actor != player) "$key|kicked" else key)
	return changed(actor, team, if (ban) "member/ban" else "member/leave", player.toString())
}

internal fun TeamDirectory.transferLeader(actor: UUID, team: TeamRecord, target: UUID): TeamResult<*> {
	if (team.leader.orElse(null) != actor) return failure(LEADER_REQUIRED)
	val row = roster.active(target, team.id)
	if (row?.kind != MembershipKind.PRIMARY || actor == target) return failure(LEADERSHIP_TARGET_INVALID)
	data.memberships[row.id] = row.copy(source = TeamId.NATIVE_PROVIDER)
	return changed(actor, team.copy(leader = Optional.of(target)), "team/transfer", target.toString())
}

internal fun TeamRecord.memberKey(player: UUID) = "${id.asString()}|$player"
internal fun TeamDirectory.blocked(id: TeamId, player: UUID) = "${id.asString()}|$player" in data.bans
