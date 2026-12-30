package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Locale
import java.util.Optional
import java.util.UUID

internal fun failure(code: TeamErrorCode) = TeamResult.Failure(code)
internal fun now() = System.currentTimeMillis()
internal fun validName(value: String) = value.isNotBlank() && value.length <= 32 && value.none(Char::isISOControl)

/** Server-thread directory. Its lifetime follows the overworld's saved data. */
class TeamDirectory internal constructor(internal val data: TeamSavedData) {
	internal val isolated = data.quarantine()
	internal val roster = Roster(data, isolated)
	internal val bindings = TeamBindings(this)

	init {
		for ([actor, context] in data.workContexts) {
			val valid = when (val target = context.owner) {
				is OwnerRef.Player -> target.playerId == actor
				is OwnerRef.Team -> roster.active(actor, target.teamId) != null
				is OwnerRef.System -> false
			}
			if (!valid) roster.select(actor, OwnerRef.Player(actor))
		}
	}

	fun memberships(player: UUID) = roster.memberships(player)

	fun teamMembers(team: TeamId) = roster.rows(team).filter { roster.active(it.playerId, team) != null }
		.mapTo(ObjectOpenHashSet()) { it.playerId }

	fun workContext(player: UUID) = data.workContexts[player] ?: WorkContextRecord.personal(player)

	fun snapshot(player: UUID): PlayerTeams {
		val rows = memberships(player)
		return PlayerTeams(
			Optional.ofNullable(rows.firstOrNull { it.kind == MembershipKind.PRIMARY }?.teamId),
			rows.filter { it.kind == MembershipKind.PART_TIME }.map { it.teamId },
			rows,
			workContext(player),
			data.sequence,
		)
	}

	internal fun visible(actor: UUID, team: TeamRecord) = team.id !in isolated && when (team.status) {
		TeamStatus.ARCHIVED -> actor == team.leader.orElse(null) || data.archiveReviewer(team, actor) || data.hasArchivedAssets(team, actor)

		TeamStatus.ACTIVE -> team.visibility != TeamVisibility.PRIVATE || roster.relation(actor, team.id) != null ||
			data.invitations.values.any { (val teamId, val playerId, val status, val expiresAt) ->
				teamId == team.id && playerId == actor && status == InvitationStatus.PENDING && expiresAt > now()
			}
	}

	internal fun nameInUse(name: String, except: TeamId? = null) = data.teams.values.any {
		it.id != except && it.status == TeamStatus.ACTIVE && it.name.equals(name, true)
	}

	internal fun select(actor: UUID, owner: OwnerRef, expected: Long): TeamResult<WorkContextRecord> {
		if (workContext(actor).revision != expected) return failure(STALE_REVISION)
		if (!canPerformMachineAction(actor, owner, MachineAction.PLACE)) return failure(INVALID_WORK_CONTEXT)
		val context = roster.select(actor, owner)
		audit(actor, owner.asString(), "work/select", owner.asString(), context.revision)
		return TeamResult.Success(context, context.revision)
	}

	fun defaultOwner(player: UUID) = workContext(player).owner

	@JvmOverloads
	fun canPerformMachineAction(actor: UUID, owner: OwnerRef, action: MachineAction, scope: String = ""): Boolean = when (owner) {
		is OwnerRef.Player -> actor == owner.playerId
		is OwnerRef.System -> false
		is OwnerRef.Team -> data.teams[owner.teamId]?.let { can(actor, it, "machine/${action.name.lowercase(Locale.ROOT)}", scope) } == true
	}

	internal fun changed(actor: UUID, team: TeamRecord, action: String, reason: String): TeamResult<TeamRecord> = changed(actor, team, action, reason, team.copy(revision = team.revision + 1))

	internal fun <T> changed(actor: UUID, team: TeamRecord, action: String, reason: String, result: T): TeamResult<T> {
		val updated = team.copy(revision = team.revision + 1)
		data.teams[team.id] = updated
		audit(actor, team.id.asString(), action, reason, updated.revision)
		return TeamResult.Success(result, updated.revision)
	}

	internal fun audit(actor: UUID, subject: String, action: String, reason: String, revision: Long, result: String = "APPLIED") {
		data.sequence++
		val event = AuditRecord(UUID.randomUUID(), actor, subject, GTPM.id(action), result, reason.take(512), now(), revision)
		data.number("AUD", event.id)
		data.audits.add(event)
		for ([key, listener] in TeamExtensions.listeners) {
			try {
				listener(event)
			} catch (error: RuntimeException) {
				GTPM.LOGGER.error("Team observer {} failed on event {}", key, event.id, error)
			}
		}
		while (data.audits.size > 4096) data.codes.remove("AUD|${data.audits.removeAt(0).id}")
	}

	internal val loaded = Object2ObjectOpenHashMap<String, MetaMachine>()

	companion object {
		@JvmStatic
		fun get(server: MinecraftServer): TeamDirectory = TeamSavedData.getOrCreate(server.overworld()).directory
	}
}

internal fun TeamDirectory.can(actor: UUID, team: TeamRecord, permission: String, scope: String = "") = permitted(actor, team, GTPM.id(permission), scope)

internal fun TeamDirectory.permitted(actor: UUID, team: TeamRecord, key: ResourceLocation, scope: String = "", at: Long = now(), allowReviewed: Boolean = false): Boolean {
	if (team.status != TeamStatus.ACTIVE || team.id in isolated) return false
	val member = roster.active(actor, team.id)
	if (key.namespace != GTPM.MOD_ID && key !in TeamExtensions.permissions) return false
	when (rule(team.id, key)) {
		Rule.DENY -> return false
		Rule.REVIEW -> if (!allowReviewed) return false
		else -> Unit
	}
	if (member != null && team.leader.orElse(null) == actor) return true
	if (member == null && (blocked(team.id, actor) || roster.relation(actor, team.id) != null)) return false
	if (data.grants.values.any { grant ->
			(val teamId, val playerId, val permission) = grant
			teamId == team.id && playerId == actor && permission == key && grant.isEffective(at) &&
				(grant.scope == scope || (grant.scope == "*" && member != null))
		}
	) {
		return true
	}
	if (shares(team.id, actor, key, scope)) return true
	if (member == null) return false
	if (key == GTPM.id("members/invite") && bindings.officer(team, actor)) return true
	if (data.roleBindings.values.any { binding ->
			(val teamId, val playerId, val role) = binding
			teamId == team.id && playerId == actor && (binding.scope == "*" || binding.scope == scope) &&
				binding.isEffective(at) && key in data.roles[role]?.permissions.orEmpty()
		}
	) {
		return true
	}
	if (key.namespace != GTPM.MOD_ID) return false
	return when (key.path) {
		"research/read" -> member.kind == MembershipKind.PRIMARY || data.benefits["${team.id.asString()}|$key"] == true

		"machine/place", "machine/view", "machine/run", "machine/insert", "machine/extract", "asset/view" ->
			member.kind == MembershipKind.PRIMARY || team.partTimeCanUseMachines

		"machine/break" -> member.kind == MembershipKind.PRIMARY || team.partTimeCanBreakMachines

		else -> false
	}
}
