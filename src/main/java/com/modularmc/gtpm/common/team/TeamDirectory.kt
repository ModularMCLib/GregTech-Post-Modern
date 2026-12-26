package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import java.util.Optional
import java.util.UUID

internal fun failure(code: TeamErrorCode) = TeamResult.Failure(code)
internal fun now() = System.currentTimeMillis()
internal fun validName(value: String) = value.isNotBlank() && value.length <= 32 && value.none(Char::isISOControl)

/** Server-thread directory. Its lifetime follows the overworld's saved data. */
class TeamDirectory internal constructor(internal val data: TeamSavedData) {
	internal val roster = Roster(data)
	internal val bindings = TeamBindings(this)

	fun memberships(player: UUID) = roster.memberships(player)

	fun teamMembers(team: TeamId) = roster.rows(team).filter { roster.active(it.playerId, team) != null }
		.mapTo(ObjectOpenHashSet()) { it.playerId }

	fun workContext(player: UUID) = data.workContexts[player] ?: WorkContextRecord.personal(player)

	fun snapshot(player: UUID): TeamSnapshot {
		val rows = memberships(player)
		return TeamSnapshot(
			Optional.ofNullable(rows.firstOrNull { it.kind == MembershipKind.PRIMARY }?.teamId),
			rows.filter { it.kind == MembershipKind.PART_TIME }.map { it.teamId },
			rows, workContext(player), data.sequence,
		)
	}

	internal fun visible(actor: UUID, team: TeamRecord) = when (team.status) {
		TeamStatus.ARCHIVED -> team.memberKey(actor) in data.archiveViewers
		TeamStatus.ACTIVE -> team.visibility != TeamVisibility.PRIVATE || roster.relation(actor, team.id) != null ||
			data.invitations.values.any { it.teamId == team.id && it.playerId == actor && it.status == InvitationStatus.PENDING && it.expiresAt > now() }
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
	fun canPerformMachineAction(actor: UUID, owner: OwnerRef, action: MachineAction, scope: String = ""): Boolean =
		when (owner) {
			is OwnerRef.Player -> actor == owner.playerId
			is OwnerRef.System -> false
			is OwnerRef.Team -> data.teams[owner.teamId]?.let { can(actor, it, "machine/${action.name.lowercase()}", scope) } == true
		}

	internal fun changed(actor: UUID, team: TeamRecord, action: String, reason: String): TeamResult<TeamRecord> =
		changed(actor, team, action, reason, team.copy(revision = team.revision + 1))

	internal fun <T> changed(actor: UUID, team: TeamRecord, action: String, reason: String, result: T): TeamResult<T> {
		val updated = team.copy(revision = team.revision + 1)
		data.teams[team.id] = updated
		audit(actor, team.id.asString(), action, reason, updated.revision)
		return TeamResult.Success(result, updated.revision)
	}

	internal fun audit(actor: UUID, subject: String, action: String, reason: String, revision: Long, result: String = "APPLIED") {
		data.sequence++
		data.audits.add(AuditRecord(UUID.randomUUID(), actor, subject, GTPM.id(action), result, reason.take(512), now(), revision))
		if (data.audits.size > 4096) data.audits.removeElements(0, 256)
	}

	fun registerAsset(asset: AssetSummary) {
		data.assets["${asset.provider}|${asset.instanceId}"] = asset
	}

	fun unregisterAsset(provider: ResourceLocation, instanceId: String) {
		data.assets.remove("$provider|$instanceId")
	}

	companion object {
		@JvmStatic
		fun get(server: MinecraftServer): TeamDirectory = TeamSavedData.getOrCreate(server.overworld()).directory
	}
}

internal fun TeamDirectory.can(actor: UUID, team: TeamRecord, permission: String, scope: String = ""): Boolean {
	if (team.status != TeamStatus.ACTIVE) return false
	val member = roster.active(actor, team.id)
	val key = GTPM.id(permission)
	when (rule(team.id, key)) {
		Rule.DENY, Rule.REVIEW -> return false
		Rule.ALLOW -> if (member != null) return true
		else -> Unit
	}
	if (member != null && team.leader.orElse(null) == actor) return true
	if (data.grants.values.any {
			it.teamId == team.id && it.playerId == actor && it.permission == key && it.isEffective(now()) &&
				(it.scope == scope || it.scope == "*" && member != null)
		}) return true
	if (shares(team.id, actor, key, scope)) return true
	if (member == null) return false
	if (data.roleBindings.values.any {
			it.teamId == team.id && it.playerId == actor && (it.scope == "*" || it.scope == scope) &&
				it.isEffective(now()) && key in data.roles[it.role]?.permissions.orEmpty()
		}) return true
	return when (permission) {
		"machine/place", "machine/view", "machine/run", "machine/insert", "machine/extract", "asset/view" ->
			member.kind == MembershipKind.PRIMARY || team.partTimeCanUseMachines
		"machine/break" -> member.kind == MembershipKind.PART_TIME && team.partTimeCanBreakMachines
		else -> false
	}
}
