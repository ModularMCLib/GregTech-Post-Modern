package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Optional
import java.util.UUID

@field:TransPrefix(valuePrefix = TEAM_ACTION)
@field:VariantEnUS("approve", "Approve")
@field:VariantZhCN("approve", "批准")
@field:VariantEnUS("reject", "Reject")
@field:VariantZhCN("reject", "驳回")
@field:VariantEnUS("reviewer", "Reviewer")
@field:VariantZhCN("reviewer", "设置审批人")
@field:VariantEnUS("quorum", "Votes required")
@field:VariantZhCN("quorum", "审批人数")
@field:VariantEnUS("cancel", "Cancel")
@field:VariantZhCN("cancel", "撤回")
internal val reviewActions = setOf("approve", "reject", "cancel", "requests", "reviewer", "quorum")

@TransPrefix(namePrefix = TEAM_VALUE)
internal enum class Execution {
	@EnumEnUS("Waiting")
	@EnumZhCN("等待执行")
	WAITING,
	APPLIED,
	FAILED,

	@EnumEnUS("Cancelled")
	@EnumZhCN("已取消")
	CANCELLED,
}

internal enum class Rule { ALLOW, DENY, REVIEW, INHERIT }

internal fun TeamDirectory.review(actor: UUID, team: TeamRecord, action: String, args: List<String>): TeamResult<*> {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val reviewer = canReview(actor, team)
	if (action == "requests") {
		return TeamResult.Success(
			data.approvals.values.filter { (val teamId, val requesterId) ->
				teamId == id && (requesterId == actor || reviewer)
			}.map { (val id, val requestType, val payload, val status) ->
				TeamText.DETAIL(id.toString(), TeamText.ITEM(requestType.toString(), payload), TeamText.ITEM(valueLabel(status), data.execution[id]?.let(::valueLabel) ?: ""))
			},
			team.revision,
		)
	}
	if (action == "quorum") {
		if (!leader) return failure(LEADER_REQUIRED)
		val count = args[0].toIntOrNull()?.takeIf { it in 1..16 } ?: return failure(INVALID_ARGUMENT)
		data.quorum[id] = count
		return changed(actor, team, "approval/quorum", count.toString())
	}
	val key = args[0].uuidOrNull() ?: return failure(INVALID_ARGUMENT)
	if (action == "reviewer") {
		if (!leader || roster.active(key, id) == null || actor == key) return failure(ACCESS_DENIED)
		val member = team.memberKey(key)
		when (args.getOrNull(1)) {
			"add" -> data.reviewers.add(member)
			"remove" -> data.reviewers.remove(member)
			else -> return failure(INVALID_ARGUMENT)
		}
		return changed(actor, team, "approval/reviewer", args.joinToString(" "))
	}
	val request = data.approvals[key]?.takeIf { it.teamId == id } ?: return failure(INVALID_ARGUMENT)
	if (action == "cancel") {
		if (request.requesterId != actor) return failure(ACCESS_DENIED)
	} else if (!reviewer || actor == request.requesterId) {
		return failure(ACCESS_DENIED)
	}
	if (request.status != ApprovalStatus.PENDING) return TeamResult.Success(request.status, team.revision)
	val voters = data.votes.getOrPut(key) { ObjectOpenHashSet() }
	val status = when {
		request.createdAt + 7 * 86400000L <= now() -> ApprovalStatus.EXPIRED
		action == "cancel" -> ApprovalStatus.WITHDRAWN
		action == "reject" -> ApprovalStatus.REJECTED
		!voters.add(actor) -> return TeamResult.Success(request.status, team.revision)
		voters.count { canReview(it, team) } < (data.quorum[id] ?: 1) -> ApprovalStatus.PENDING
		else -> ApprovalStatus.APPROVED
	}
	val decision = request.withDecision(status, actor, now())
	data.approvals[key] = decision
	audit(actor, id.asString(), "approval/$action", "$key", team.revision, status.name)
	if (status == ApprovalStatus.APPROVED) return executeDecision(decision)
	if (status != ApprovalStatus.PENDING) {
		data.execution[key] = Execution.CANCELLED
		cleanupRequestState(key)
	}
	return TeamResult.Success(status, team.revision)
}

internal fun TeamDirectory.canReview(actor: UUID, team: TeamRecord): Boolean = when (team.status) {
	TeamStatus.ARCHIVED -> data.archiveReviewer(team, actor)
	TeamStatus.ACTIVE -> roster.active(actor, team.id) != null && (team.memberKey(actor) in data.reviewers || can(actor, team, "approval/review"))
}

private fun TeamDirectory.canRequest(actor: UUID, team: TeamRecord, action: String, payload: String): Boolean = when {
	team.status == TeamStatus.ARCHIVED -> action in setOf("dispose", "offer") && (team.leader.orElse(null) == actor || canViewSelection(actor, team, payload))
	else -> team.leader.orElse(null) == actor
}

internal fun TeamDirectory.soloLeader(actor: UUID, team: TeamRecord) = team.leader.orElse(null) == actor && when (team.status) {
	TeamStatus.ACTIVE -> roster.size(team.id) == 1
	TeamStatus.ARCHIVED -> team.id in data.archivedSolo
}

internal fun Rule.direct(leader: Boolean, solo: Boolean) = leader && (this == Rule.ALLOW || (solo && this == Rule.INHERIT))

internal fun TeamDirectory.request(actor: UUID, team: TeamRecord, action: String, payload: String, key: UUID): TeamResult<*> {
	if (!canRequest(actor, team, action, payload)) return failure(ACCESS_DENIED)
	val type = GTPM.id(action)
	val identity = "${team.id.asString()}|$actor|$type|$payload"
	data.completed[key]?.let { return if (it == identity) TeamResult.Success(key, team.revision) else failure(CONFLICT) }
	val rule = rule(team.id, type)
	if (rule == Rule.DENY) return failure(ACCESS_DENIED)
	val existing = data.approvals.values.firstOrNull {
		it.id == key || (
			it.teamId == team.id && it.requesterId == actor && it.requestType == type && it.payload == payload &&
				it.expectedRevision == team.revision && it.status == ApprovalStatus.PENDING && it.createdAt + 7 * 86400000L > now()
			)
	}
	if (existing != null) {
		return if (existing.requesterId == actor && existing.teamId == team.id && existing.requestType == type &&
			existing.payload == payload &&
			existing.status in setOf(ApprovalStatus.PENDING, ApprovalStatus.APPROVED, ApprovalStatus.APPLIED)
		) {
			TeamResult.Success(existing.id, team.revision)
		} else {
			failure(CONFLICT)
		}
	}
	if (action in assetActions) {
		val versions = assetVersions(team, action, payload)
		if (action != "archive" && versions.isEmpty()) return failure(INVALID_ARGUMENT)
		data.requestedAssets[key] = versions
	}
	val leader = team.leader.orElse(null) == actor
	val solo = soloLeader(actor, team)
	if (rule.direct(leader, solo)) {
		val response = executeOperation(actor, team, action, payload, key)
		data.requestedAssets.remove(key)
		if (response is TeamResult.Success) data.completed[key] = identity
		audit(
			actor,
			team.id.asString(),
			"approval/direct",
			"$key $action solo=$solo",
			team.revision,
			if (response is TeamResult.Success) "APPLIED" else "FAILED",
		)
		return response
	}
	val time = now()
	val request = ApprovalRequestRecord(key, team.id, actor, type, payload, team.revision, ApprovalStatus.PENDING, Optional.empty(), time, time)
	data.number("REQ", key)
	data.approvals[key] = request
	data.execution[key] = Execution.WAITING
	data.policyAtRequest[key] = ancestry(team.id).joinToString { "${it.value}@${data.teams[it]?.revision}" }
	audit(actor, team.id.asString(), "approval/submit", "$key $type", team.revision, "PENDING")
	return TeamResult.Success(key, team.revision)
}

private fun TeamDirectory.executeDecision(row: ApprovalRequestRecord): TeamResult<*> {
	val team = data.teams[row.teamId] ?: return failure(TEAM_NOT_FOUND)
	val key = row.id
	val voters = data.votes[key].orEmpty()
	val result = when {
		row.status != ApprovalStatus.APPROVED || data.execution[key] != Execution.WAITING -> return failure(CONFLICT)
		!canRequest(row.requesterId, team, row.requestType.path, row.payload) -> failure(ACCESS_DENIED)
		row.expectedRevision != team.revision || data.policyAtRequest[key] != ancestry(team.id).joinToString { "${it.value}@${data.teams[it]?.revision}" } -> failure(STALE_REVISION)
		row.requestType.path in assetActions && data.requestedAssets[key] != assetVersions(team, row.requestType.path, row.payload) -> failure(STALE_REVISION)
		row.createdAt + 7 * 86400000L <= now() || rule(team.id, row.requestType) == Rule.DENY -> failure(ACCESS_DENIED)
		voters.count { it != row.requesterId && canReview(it, team) } < (data.quorum[team.id] ?: 1) -> failure(ACCESS_DENIED)
		else -> executeOperation(row.requesterId, team, row.requestType.path, row.payload, key)
	}
	val applied = result is TeamResult.Success
	data.execution[key] = if (applied) Execution.APPLIED else Execution.FAILED
	data.approvals[key] = row.copy(status = if (applied) ApprovalStatus.APPLIED else ApprovalStatus.FAILED, updatedAt = now())
	cleanupRequestState(key)
	audit(row.requesterId, row.teamId.asString(), "approval/execute", "$key ${(result as? TeamResult.Failure)?.code?.name.orEmpty()}", team.revision, data.execution.getValue(key).name)
	return result
}

private fun TeamDirectory.cleanupRequestState(key: UUID) {
	data.requestedAssets.remove(key)
	data.policyAtRequest.remove(key)
	data.votes.remove(key)
}

internal fun TeamDirectory.recoverRequests() {
	for (row in data.approvals.values.toList()) {
		if (row.teamId in isolated) continue
		if (row.status == ApprovalStatus.APPROVED && data.execution[row.id] == Execution.WAITING) executeDecision(row)
		if (row.status == ApprovalStatus.PENDING && row.createdAt + 7 * 86400000L <= now()) {
			data.approvals[row.id] = row.copy(status = ApprovalStatus.EXPIRED, updatedAt = now())
			data.execution[row.id] = Execution.CANCELLED
			cleanupRequestState(row.id)
			audit(row.requesterId, row.teamId.asString(), "approval/expire", row.id.toString(), row.expectedRevision, "EXPIRED")
		}
	}
}

private fun TeamDirectory.executeOperation(actor: UUID, team: TeamRecord, action: String, input: String, id: UUID): TeamResult<*> = when (action) {
	"research", "business" -> operation(actor, team, action, input, id)
	in assetActions -> assetAction(actor, team, action, input)
	in relationActions -> relations(actor, team, action, input)
	in accessActions -> authorization(actor, team, action, input, id)
	else -> failure(UNKNOWN_OPERATION)
}
