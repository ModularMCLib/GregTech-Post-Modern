package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import com.google.common.collect.Lists

import java.util.UUID

internal fun TeamDirectory.requests(actor: UUID, team: TeamRecord, server: MinecraftServer): Page? = with(data) {
	val reviewer = canReview(actor, team)
	val leader = team.leader.orElse(null) == actor
	val id = team.id
	val visible = approvals.values.filter { (val teamId, val requesterId) -> teamId == id && (reviewer || requesterId == actor) }
	if (!reviewer && roster.active(actor, id) == null && visible.isEmpty()) return null
	val rows = Lists.transform(visible.sortedByDescending { it.createdAt }) { (val requestId = id, val requestType, val requesterId, val status, val expectedRevision) ->
		val row = Row(
			requestId.toString(),
			actionLabel(requestType.path),
			type = RowType.REQUEST,
			code = number("REQ", requestId),
			subtitle = Component.literal(server.playerName(requesterId)),
			state = valueLabel(status),
			icon = requestType.path,
			category = status.name,
		)
		if (status == ApprovalStatus.PENDING) {
			if (requesterId == actor) {
				row.actions.add("cancel")
			} else if (reviewer) {
				row.actions.add("reject")
				if (expectedRevision == team.revision && actor !in votes[requestId].orEmpty()) row.actions.add("approve")
			}
		}
		row
	}
	Page(rows, if (leader && team.status == TeamStatus.ACTIVE) listOf("reviewer", "quorum") else emptyList())
}

internal fun TeamDirectory.requestDetails(actor: UUID, team: TeamRecord, row: Row, server: MinecraftServer) = with(data) {
	(val id, val requesterId, val payload, val status, val createdAt, val expectedRevision, val reviewerId) = approvals.getValue(UUID.fromString(row.key))
	val voters = votes[id].orEmpty()
	val progress = Review(
		requesterId.toString(),
		createdAt,
		if (status == ApprovalStatus.PENDING) voters.count { canReview(it, team) } else voters.size,
		quorum[team.id] ?: 1,
		execution[id] ?: Execution.WAITING,
		Component.literal(team.name),
		Component.literal(payload),
	)
	row.review = progress
	val args = payload.split(' ')
	val scope = when (row.icon) {
		"grant", "appoint" -> args.getOrNull(2)
		"offer", "dispose" -> args.first()
		else -> null
	}
	val machine = if (scope != null && (can(actor, team, "asset/view") || archiveViewer(team, actor))) assets["$machines|$scope"]?.takeIf { it.owner == OwnerRef.Team(team.id) } else null
	if (machine != null) {
		progress.device = machine.displayName
		progress.location = machineLocation(machine.key)
		progress.subject = TeamText.ITEM(Component.translatable(machine.displayName), number("EQ", machine.key))
	}
	when (row.icon) {
		"grant", "appoint" -> {
			val target = args.first().uuidOrNull()?.let(server::playerName) ?: args.first()
			if (machine == null) progress.subject = Component.literal(target)
			val permission = args.getOrNull(1).orEmpty()
			val label = if (row.icon == "grant") permissionLabel(permission) else RecordLabel.ROLE(permission)
			val expires = args.getOrNull(3)?.toLongOrNull()?.takeIf { it > 0 }?.let(::timeLabel) ?: TeamText.PERMANENT()
			val range = when {
				machine != null -> RecordLabel.MACHINE_SCOPE(number("EQ", machine.key))
				scope == null || scope == "*" -> RecordLabel.ALL_SCOPE()
				else -> RecordLabel.SCOPE(scope)
			}
			progress.impact = TeamText.ITEM(RecordLabel.GRANT_TO(target, label), TeamText.ITEM(range, expires))
		}

		"archive" -> progress.impact = FormLabel.ARCHIVE_WARNING()

		"offer" -> {
			val owner = args.getOrNull(1).orEmpty()
			val target = owner.substringAfter(':').uuidOrNull()
			val name = when {
				target == null -> owner
				owner.startsWith("player:") -> server.playerName(target)
				else -> teams[TeamId.nativeTeam(target)]?.takeIf { visible(actor, it) }?.name ?: owner
			}
			progress.impact = RecordLabel.HANDOVER(name)
		}

		"role" -> {
			progress.subject = RecordLabel.ROLE(args.first())
			val rights = args.getOrNull(1).orEmpty().split(',')
			val summary = Component.empty()
			rights.forEachIndexed { index, key ->
				if (index > 0) summary.append(" · ")
				summary.append(permissionLabel(key))
			}
			progress.impact = summary
		}

		"policy" -> {
			fun flag(index: Int) = if (args.getOrNull(index) == "true") TeamText.ALLOW() else TeamText.DENY()
			progress.impact = TeamText.ITEM(TeamText.ACCESS(FormLabel.USE(), flag(0)), TeamText.ACCESS(FormLabel.BREAK(), flag(1)))
		}

		"dispose" -> progress.impact = FormLabel.PUBLIC_WARNING()

		"research" -> {
			val target = args.getOrNull(1)?.uuidOrNull()
			val name = when (args.first()) {
				"POSITION" -> positions[target]?.takeIf { it.teamId == team.id }?.name
				"PROJECT" -> projectNames[target]?.takeIf { projects[target] == team.id }
				else -> null
			}
			val policy = valueLabel(args.first())
			progress.impact = if (name == null) policy else TeamText.ITEM(policy, name)
		}
	}
	row.details.add(RecordLabel.TARGET(progress.subject))
	progress.location?.let(row.details::add)
	row.details.add(progress.impact)
	row.details.add(RecordLabel.CREATED(timeLabel(createdAt)))
	row.details.add(RecordLabel.VOTES(progress.votes, progress.required))
	row.details.add(RecordLabel.EXECUTION(valueLabel(progress.execution)))
	if (expectedRevision != team.revision && status == ApprovalStatus.PENDING) row.details.add(0, RecordLabel.URGENT())
	reviewerId.orElse(null)?.let { row.details.add(RecordLabel.REVIEWER(server.playerName(it))) }
	for (voter in voters) row.details.add(RecordLabel.VOTED(server.playerName(voter)))
	requestedAssets[id]?.let { row.details.add(RecordLabel.INCLUDED(it.size)) }
	if (status == ApprovalStatus.PENDING && requesterId == actor) row.details.add(RecordLabel.DEFERRED())
	if (payload.isNotBlank()) row.details.add(RecordLabel.RAW(payload))
}
