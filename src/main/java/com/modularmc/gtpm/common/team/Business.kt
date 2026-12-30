package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

internal fun TeamDirectory.readableResearch(actor: UUID): Set<OwnerRef> = with(data) {
	val result = ObjectOpenHashSet<OwnerRef>()
	result.add(OwnerRef.Player(actor))
	for (member in roster.memberships(actor)) {
		val id = member.teamId
		val team = teams.getValue(id)
		val mode = researchPolicy[id] ?: ResearchSharing.MEMBERS
		val target = researchScope[id]
		if (!can(actor, team, "research/read", target?.toString().orEmpty())) continue
		val include = when (mode) {
			ResearchSharing.MEMBERS, ResearchSharing.PARTICIPANTS -> true

			ResearchSharing.POSITION -> team.leader.orElse(null) == actor || (
				target != null && assignments.values.any { (val teamId, val playerId, val active, val positionId) ->
					teamId == id && playerId == actor && active && positionId.orElse(null) == target
				}
				)

			ResearchSharing.PROJECT -> team.leader.orElse(null) == actor || (
				target != null && projects[target] == id && actor in participants[target].orEmpty()
				)
		}
		if (include) result.add(OwnerRef.Team(id))
	}
	val read = GTPM.id("research/read")
	for ((val teamId, val active) in allianceMembers.values) {
		if (!active || !shares(teamId, actor, read, "shared")) continue
		val team = teams[teamId] ?: continue
		if (permitted(actor, team, read, "shared")) result.add(OwnerRef.Team(teamId))
	}
	result.toSet()
}

internal fun TeamDirectory.completeResearch(id: TeamId, key: UUID, participants: Set<UUID>, result: ResourceLocation): TeamResult<Set<UUID>> {
	if (id in isolated) return failure(TEAM_NOT_FOUND)
	val team = data.teams[id] ?: return failure(TEAM_NOT_FOUND)
	val signature = "${id.asString()}|$result"
	val previous = data.researchReceipts[key]
	if (previous != null) {
		if (previous != signature) return failure(CONFLICT)
		return TeamResult.Success(data.researchAwards[key].orEmpty().toSet(), team.revision)
	}
	if (team.status != TeamStatus.ACTIVE) return failure(TEAM_ARCHIVED)
	val awards = ObjectOpenHashSet<UUID>()
	if (data.researchPolicy[id] == ResearchSharing.PARTICIPANTS) {
		for (actor in participants) if (roster.active(actor, id) != null) awards.add(actor)
	}
	data.researchReceipts[key] = signature
	data.researchAwards[key] = awards
	audit(UUID(0, 0), id.asString(), "research/complete", "$key $result ${awards.size}", team.revision)
	return TeamResult.Success(awards.toSet(), team.revision)
}

internal fun TeamDirectory.operation(actor: UUID, team: TeamRecord, action: String, input: String, key: UUID): TeamResult<*> {
	if (action == "research") {
		val mode = input.substringBefore(' ').enumOrNull<ResearchSharing>() ?: return failure(INVALID_ARGUMENT)
		val target = input.substringAfter(' ', "").uuidOrNull()
		when (mode) {
			ResearchSharing.POSITION -> if (target == null || data.positions[target]?.teamId != team.id) return failure(INVALID_ARGUMENT)
			ResearchSharing.PROJECT -> if (target == null || data.projects[target] != team.id) return failure(INVALID_ARGUMENT)
			else -> if (target != null) return failure(INVALID_ARGUMENT)
		}
		if (target != null) data.researchScope[team.id] = target else data.researchScope.remove(team.id)
		data.researchPolicy[team.id] = mode
		return changed(actor, team, "research/policy", input)
	}
	val type = ResourceLocation.tryParse(input.substringBefore(' ')) ?: return failure(INVALID_ARGUMENT)
	val operation = TeamExtensions.operations[type] ?: return failure(PROVIDER_UNAVAILABLE)
	if (!permitted(actor, team, operation.permission, allowReviewed = true)) return failure(ACCESS_DENIED)
	val request = BusinessRequest(key, team.id, actor, team.revision, input.substringAfter(' ', ""))
	val result = try {
		operation.execute(request)
	} catch (error: RuntimeException) {
		GTPM.LOGGER.error("Team operation {} request {} failed for {}", type, key, team.id, error)
		failure(PROVIDER_UNAVAILABLE)
	}
	if (result is TeamResult.Success) return changed(actor, data.teams.getValue(team.id), "business/execute", "$key $type ${result.value}", result.value)
	return result
}

internal fun TeamDirectory.archiveConsumers(team: TeamId) {
	for ([id, consumer] in TeamExtensions.consumers) {
		val job = UUID.randomUUID()
		data.archiveJobs[job] = team
		data.jobPolicies[job] = consumer.policy
		data.jobProviders[job] = id
	}
	finishArchiveJobs()
}

internal fun TeamDirectory.finishArchiveJobs() {
	for ([job, team] in data.archiveJobs.toMap()) {
		if (job in data.jobResults || team in isolated) continue
		val record = data.teams[team] ?: continue
		if (record.status != TeamStatus.ARCHIVED) continue
		val provider = data.jobProviders.getValue(job)
		val handler = TeamExtensions.consumers[provider] ?: continue
		val policy = data.jobPolicies.getValue(job)
		val result = try {
			handler.apply.invoke(team, job, policy)
		} catch (error: RuntimeException) {
			GTPM.LOGGER.error("Archive job {} for team {} failed in {}", job, team, provider, error)
			failure(PROVIDER_UNAVAILABLE)
		}
		if (result is TeamResult.Failure && result.code == PROVIDER_UNAVAILABLE) continue
		data.jobResults[job] = when (result) {
			is TeamResult.Success -> result.value.take(512)
			is TeamResult.Failure -> result.code.name
		}
		audit(
			UUID(0, 0),
			team.asString(),
			"archive/business",
			"$job $provider $policy ${data.jobResults[job]}",
			record.revision,
			if (result is TeamResult.Success) "APPLIED" else "FAILED",
		)
	}
}
