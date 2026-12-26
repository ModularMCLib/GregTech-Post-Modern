package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.MembershipKind
import com.modularmc.gtpm.api.team.MembershipRecord
import com.modularmc.gtpm.api.team.MembershipStatus
import com.modularmc.gtpm.api.team.ExternalBinding
import com.modularmc.gtpm.api.team.ExternalBindingStatus
import com.modularmc.gtpm.api.team.GroupLink
import com.modularmc.gtpm.api.team.InvitationRecord
import com.modularmc.gtpm.api.team.InvitationStatus
import com.modularmc.gtpm.api.team.JoinPolicy
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.api.team.OwnerRef
import com.modularmc.gtpm.api.team.TeamErrorCode
import com.modularmc.gtpm.api.team.TeamGrant
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.TeamResult
import com.modularmc.gtpm.api.team.TeamStatus
import com.modularmc.gtpm.api.team.TeamVisibility
import com.modularmc.gtpm.api.team.TeamSnapshot
import com.modularmc.gtpm.api.team.WorkContextRecord
import com.modularmc.gtpm.api.team.AllianceMember
import com.modularmc.gtpm.api.team.ApprovalRequestRecord
import com.modularmc.gtpm.api.team.ApprovalStatus
import com.modularmc.gtpm.api.team.AssetSummary
import com.modularmc.gtpm.api.team.AssignmentRecord
import com.modularmc.gtpm.api.team.AuditRecord
import com.modularmc.gtpm.api.team.DepartmentRecord
import com.modularmc.gtpm.api.team.PositionRecord
import com.modularmc.gtpm.api.team.RoleBinding
import com.modularmc.gtpm.api.team.RoleDefinition

import net.minecraft.Util
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectLists
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet
import it.unimi.dsi.fastutil.objects.ObjectSets

import java.util.Optional
import java.util.UUID

class TeamService private constructor(private val savedData: TeamSavedData) {
	private val teams = Object2ObjectOpenHashMap<TeamId, TeamRecord>()
	private val memberships = Object2ObjectOpenHashMap<UUID, MembershipRecord>()
	private val membershipIdsByPlayer = Object2ObjectOpenHashMap<UUID, ObjectOpenHashSet<UUID>>()
	private val membershipIdsByTeam = Object2ObjectOpenHashMap<TeamId, ObjectOpenHashSet<UUID>>()
	private val workContexts = Object2ObjectOpenHashMap<UUID, WorkContextRecord>()
	private val invitations = Object2ObjectOpenHashMap<UUID, InvitationRecord>()
	private val externalBindings = Object2ObjectOpenHashMap<String, ExternalBinding>()
	private val grants = Object2ObjectOpenHashMap<UUID, TeamGrant>()
	private val groupLinks = Object2ObjectOpenHashMap<UUID, GroupLink>()
	private val allianceMembers = Object2ObjectOpenHashMap<String, AllianceMember>()
	private val roles = Object2ObjectOpenHashMap<ResourceLocation, RoleDefinition>()
	private val roleBindings = Object2ObjectOpenHashMap<UUID, RoleBinding>()
	private val departments = Object2ObjectOpenHashMap<UUID, DepartmentRecord>()
	private val positions = Object2ObjectOpenHashMap<UUID, PositionRecord>()
	private val assignments = Object2ObjectOpenHashMap<UUID, AssignmentRecord>()
	private val approvals = Object2ObjectOpenHashMap<UUID, ApprovalRequestRecord>()
	private val assets = Object2ObjectOpenHashMap<String, AssetSummary>()
	private val audits = ObjectArrayList<AuditRecord>()

	init {
		rebuildIndexes()
	}

	fun findTeam(id: TeamId): Optional<TeamRecord> = Optional.ofNullable(teams[id])

	fun primaryTeam(playerId: UUID): Optional<TeamId> = activeMemberships(playerId).firstOrNull { it.kind == MembershipKind.PRIMARY }
		?.let { Optional.of(it.teamId) }
		?: Optional.empty()

	fun partTimeTeams(playerId: UUID): ObjectSet<TeamId> {
		val result = ObjectOpenHashSet<TeamId>()
		for (membership in activeMemberships(playerId)) {
			if (membership.kind == MembershipKind.PART_TIME) result.add(membership.teamId)
		}
		return ObjectSets.unmodifiable(result)
	}

	fun memberships(playerId: UUID): ObjectList<MembershipRecord> {
		val result = ObjectArrayList<MembershipRecord>()
		result.addAll(activeMemberships(playerId))
		return ObjectLists.unmodifiable(result)
	}

	fun teamMembers(teamId: TeamId): ObjectSet<UUID> {
		val result = ObjectOpenHashSet<UUID>()
		for (membership in activeMembershipsForTeam(teamId)) result.add(membership.playerId)
		return ObjectSets.unmodifiable(result)
	}

	fun workContext(playerId: UUID): WorkContextRecord = workContexts[playerId] ?: WorkContextRecord.personal(playerId)

	fun snapshot(playerId: UUID): TeamSnapshot {
		val memberships = memberships(playerId)
		val partTime = ObjectArrayList<TeamId>()
		for (membership in memberships) {
			if (membership.kind == MembershipKind.PART_TIME) partTime.add(membership.teamId)
		}
		return TeamSnapshot(
			primary = primaryTeam(playerId),
			partTime = partTime,
			memberships = memberships,
			workContext = workContext(playerId),
			revision = workContext(playerId).revision,
		)
	}

	fun teams(): ObjectList<TeamRecord> {
		val result = ObjectArrayList<TeamRecord>()
		result.addAll(teams.values)
		return ObjectLists.unmodifiable(result)
	}

	fun invitations(playerId: UUID): ObjectList<InvitationRecord> {
		val result = ObjectArrayList<InvitationRecord>()
		for (invitation in invitations.values) {
			if (invitation.playerId == playerId && invitation.status == InvitationStatus.PENDING) result.add(invitation)
		}
		return ObjectLists.unmodifiable(result)
	}

	fun externalBindings(teamId: TeamId): ObjectList<ExternalBinding> {
		val result = ObjectArrayList<ExternalBinding>()
		for (binding in externalBindings.values) if (binding.teamId == teamId) result.add(binding)
		return ObjectLists.unmodifiable(result)
	}

	fun createTeam(playerId: UUID, requestedName: String): TeamRecord {
		val name = requestedName.trim()
		require(name.isNotEmpty()) { "Team name cannot be blank" }
		require(name.length <= MAX_TEAM_NAME_LENGTH) { "Team name is too long" }
		require(primaryTeam(playerId).isEmpty) { "Player already has a primary team" }

		val id = TeamId.nativeTeam(UUID.randomUUID())
		val team = TeamRecord.create(id, name, playerId, now())
		teams[id] = team
		addMembership(MembershipRecord.active(playerId, id, MembershipKind.PRIMARY, now()))
		workContexts[playerId] = WorkContextRecord(playerId, OwnerRef.Team(id), 1)
		persist()
		return team
	}

	fun createTeamCommand(playerId: UUID, requestedName: String): TeamResult<TeamRecord> {
		val name = requestedName.trim()
		if (!isValidName(name)) return TeamResult.Failure(TeamErrorCode.INVALID_NAME)
		if (primaryTeam(playerId).isPresent) return TeamResult.Failure(TeamErrorCode.PRIMARY_ALREADY_ASSIGNED)
		if (teams.values.any { it.status == TeamStatus.ACTIVE && it.name.equals(name, ignoreCase = true) }) {
			return TeamResult.Failure(TeamErrorCode.NAME_ALREADY_USED)
		}
		return TeamResult.Success(createTeam(playerId, name), workContext(playerId).revision)
	}

	fun joinCommand(playerId: UUID, teamId: TeamId, kind: MembershipKind, expectedRevision: Long? = null): TeamResult<MembershipRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (expectedRevision != null && expectedRevision != team.revision) {
			return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		}
		if (activeMemberships(playerId).any { it.teamId == teamId }) {
			return TeamResult.Failure(TeamErrorCode.ALREADY_MEMBER)
		}
		if (kind == MembershipKind.PRIMARY && primaryTeam(playerId).isPresent) {
			return TeamResult.Failure(TeamErrorCode.PRIMARY_ALREADY_ASSIGNED)
		}
		return TeamResult.Success(join(playerId, teamId, kind), team.revision + 1)
	}

	fun invite(
		actorId: UUID,
		teamId: TeamId,
		playerId: UUID,
		kind: MembershipKind,
		expiresAt: Long,
		expectedRevision: Long,
	): TeamResult<InvitationRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (activeMemberships(playerId).any { it.teamId == teamId }) return TeamResult.Failure(TeamErrorCode.ALREADY_MEMBER)
		val existing = invitations.values.firstOrNull {
			it.teamId == teamId && it.playerId == playerId && it.status == InvitationStatus.PENDING
		}
		if (existing != null) return TeamResult.Success(existing, team.revision)
		val invitation = InvitationRecord(UUID.randomUUID(), teamId, playerId, kind, actorId, now(), expiresAt)
		invitations[invitation.id] = invitation
		persist()
		return TeamResult.Success(invitation, team.revision)
	}

	fun acceptInvite(playerId: UUID, invitationId: UUID): TeamResult<MembershipRecord> {
		val invitation = invitations[invitationId] ?: return TeamResult.Failure(TeamErrorCode.INVITE_NOT_FOUND)
		if (invitation.playerId != playerId) return TeamResult.Failure(TeamErrorCode.ACCESS_DENIED)
		if (invitation.status != InvitationStatus.PENDING) {
			return TeamResult.Failure(
				if (invitation.status == InvitationStatus.EXPIRED) TeamErrorCode.INVITE_EXPIRED else TeamErrorCode.INVITE_REVOKED,
			)
		}
		if (invitation.expiresAt <= now()) {
			invitations[invitation.id] = invitation.withStatus(InvitationStatus.EXPIRED)
			persist()
			return TeamResult.Failure(TeamErrorCode.INVITE_EXPIRED)
		}
		val joined = joinCommand(playerId, invitation.teamId, invitation.requestedKind)
		if (joined is TeamResult.Success) {
			invitations[invitation.id] = invitation.withStatus(InvitationStatus.ACCEPTED)
			persist()
		}
		return joined
	}

	fun declineInvite(playerId: UUID, invitationId: UUID): TeamResult<Unit> {
		val invitation = invitations[invitationId] ?: return TeamResult.Failure(TeamErrorCode.INVITE_NOT_FOUND)
		if (invitation.playerId != playerId) return TeamResult.Failure(TeamErrorCode.ACCESS_DENIED)
		if (invitation.status != InvitationStatus.PENDING) return TeamResult.Failure(TeamErrorCode.INVITE_REVOKED)
		invitations[invitation.id] = invitation.withStatus(InvitationStatus.DECLINED)
		persist()
		return TeamResult.Success(Unit, teams[invitation.teamId]?.revision ?: 0)
	}

	fun join(playerId: UUID, teamId: TeamId, kind: MembershipKind): MembershipRecord {
		val team = requireActiveTeam(teamId)
		require(activeMemberships(playerId).none { it.teamId == teamId }) {
			"Player is already a member of this team"
		}
		if (kind == MembershipKind.PRIMARY) {
			require(primaryTeam(playerId).isEmpty) { "Player already has a primary team" }
		}
		val membership = MembershipRecord.active(playerId, team.id, kind, now())
		addMembership(membership)
		if (kind == MembershipKind.PRIMARY && primaryTeam(playerId).get() == team.id) {
			workContexts[playerId] = WorkContextRecord(playerId, OwnerRef.Team(team.id), workContext(playerId).revision + 1)
		}
		persist()
		return membership
	}

	fun leave(playerId: UUID, teamId: TeamId) {
		val membership = activeMemberships(playerId).singleOrNull { it.teamId == teamId }
			?: error("Player is not an active member of this team")
		val team = requireActiveTeam(teamId)
		require(team.leader.orElse(null) != playerId || membership.kind != MembershipKind.PRIMARY) {
			"Team leader must transfer leadership before leaving"
		}
		memberships[membership.id] = membership.end(now())
		if (workContext(playerId).owner == OwnerRef.Team(teamId)) {
			workContexts[playerId] =
				WorkContextRecord.personal(playerId).copy(revision = workContext(playerId).revision + 1)
		}
		persist()
	}

	fun archive(teamId: TeamId, actorId: UUID) {
		val team = requireActiveTeam(teamId)
		require(team.leader.orElse(null) == actorId) { "Only the team leader can archive this team" }
		teams[teamId] = team.withStatus(TeamStatus.ARCHIVED, team.revision + 1)
		for (membership in activeMembershipsForTeam(teamId)) {
			if (workContext(membership.playerId).owner == OwnerRef.Team(teamId)) {
				val revision = workContext(membership.playerId).revision + 1
				workContexts[membership.playerId] =
					WorkContextRecord(membership.playerId, OwnerRef.Player(membership.playerId), revision)
			}
		}
		persist()
	}

	fun archiveCommand(teamId: TeamId, actorId: UUID, expectedRevision: Long): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		archive(teamId, actorId)
		return TeamResult.Success(teams.getValue(teamId), team.revision + 1)
	}

	fun recover(teamId: TeamId, actorId: UUID): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ARCHIVED) return TeamResult.Failure(TeamErrorCode.ACCESS_DENIED)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (activeMembershipsForTeam(teamId).none { it.playerId == actorId && it.kind == MembershipKind.PRIMARY }) {
			return TeamResult.Failure(TeamErrorCode.PRIMARY_REQUIRED)
		}
		val recovered = team.withStatus(TeamStatus.ACTIVE, team.revision + 1)
		teams[teamId] = recovered
		persist()
		return TeamResult.Success(recovered, recovered.revision)
	}

	fun transferLeadership(
		teamId: TeamId,
		actorId: UUID,
		targetId: UUID,
		expectedRevision: Long,
	): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val target = activeMembershipsForTeam(teamId).singleOrNull {
			it.playerId == targetId && it.kind == MembershipKind.PRIMARY
		}	?: return TeamResult.Failure(TeamErrorCode.LEADERSHIP_TARGET_INVALID)
		if (target.status != MembershipStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.LEADERSHIP_TARGET_INVALID)
		val updated = team.withLeader(targetId, team.revision + 1)
		teams[teamId] = updated
		persist()
		return TeamResult.Success(updated, updated.revision)
	}

	fun renameTeam(
		teamId: TeamId,
		actorId: UUID,
		name: String,
		shortName: String,
		description: String,
		expectedRevision: Long,
	): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val normalized = name.trim()
		if (!isValidName(normalized)) return TeamResult.Failure(TeamErrorCode.INVALID_NAME)
		if (teams.values.any { it.id != teamId && it.status == TeamStatus.ACTIVE && it.name.equals(normalized, true) }) {
			return TeamResult.Failure(TeamErrorCode.NAME_ALREADY_USED)
		}
		val updated = team.withProfile(normalized, shortName.trim(), description.trim(), team.revision + 1)
		teams[teamId] = updated
		persist()
		return TeamResult.Success(updated, updated.revision)
	}

	fun setJoinPolicy(
		teamId: TeamId,
		actorId: UUID,
		joinPolicy: JoinPolicy,
		visibility: TeamVisibility,
		expectedRevision: Long,
	): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val updated = team.withJoinPolicy(joinPolicy, visibility, team.revision + 1)
		teams[teamId] = updated
		persist()
		return TeamResult.Success(updated, updated.revision)
	}

	fun setWorkContext(playerId: UUID, owner: OwnerRef, expectedRevision: Long): WorkContextRecord {
		val current = workContext(playerId)
		require(current.revision == expectedRevision) { "Work context revision is stale" }
		validateWorkContext(playerId, owner)
		val next = WorkContextRecord(playerId, owner, current.revision + 1)
		workContexts[playerId] = next
		persist()
		return next
	}

	fun defaultOwner(playerId: UUID): OwnerRef {
		val selected = workContext(playerId).owner
		return when (selected) {
			is OwnerRef.Player -> selected
			is OwnerRef.Team -> if (canAccessTeamMachine(playerId, selected.teamId, false)) selected else OwnerRef.Player(playerId)
			is OwnerRef.System -> OwnerRef.Player(playerId)
		}
	}

	fun canAccessMachine(actorId: UUID, owner: OwnerRef, breaking: Boolean): Boolean = when (owner) {
		is OwnerRef.Player -> owner.playerId == actorId
		is OwnerRef.Team -> canAccessTeamMachine(actorId, owner.teamId, breaking)
		is OwnerRef.System -> false
	}

	fun canPerformMachineAction(actorId: UUID, owner: OwnerRef, action: MachineAction): Boolean = when (owner) {
		is OwnerRef.Player -> owner.playerId == actorId
		is OwnerRef.System -> false
		is OwnerRef.Team -> {
			val team = teams[owner.teamId]
			val membership = activeMemberships(actorId).singleOrNull { it.teamId == owner.teamId }
			if (team == null || membership == null || team.status != TeamStatus.ACTIVE) {
				false
			} else if (hasGrant(actorId, owner.teamId, action)) {
				true
			} else {
				when (action) {
					MachineAction.VIEW, MachineAction.RUN, MachineAction.INSERT, MachineAction.EXTRACT ->
						membership.kind == MembershipKind.PRIMARY || team.partTimeCanUseMachines
					MachineAction.CONFIGURE -> membership.kind == MembershipKind.PRIMARY && team.leader.orElse(null) == actorId
					MachineAction.BREAK -> if (membership.kind == MembershipKind.PRIMARY) {
						team.leader.orElse(null) == actorId
					} else {
						team.partTimeCanBreakMachines
					}
					MachineAction.TRANSFER -> team.leader.orElse(null) == actorId
				}
			}
		}
	}

	fun setPartTimeMachinePolicy(actorId: UUID, teamId: TeamId, canUse: Boolean, canBreak: Boolean) {
		val team = requireActiveTeam(teamId)
		require(team.leader.orElse(null) == actorId) { "Only the team leader can change the machine policy" }
		teams[teamId] = team.withPolicy(canUse, canBreak, team.revision + 1)
		persist()
	}

	fun setPartTimeMachinePolicyCommand(
		actorId: UUID,
		teamId: TeamId,
		canUse: Boolean,
		canBreak: Boolean,
		expectedRevision: Long,
	): TeamResult<TeamRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val updated = team.withPolicy(canUse, canBreak, team.revision + 1)
		teams[teamId] = updated
		persist()
		return TeamResult.Success(updated, updated.revision)
	}

	fun bindExternal(
		actorId: UUID,
		provider: ResourceLocation,
		externalId: String,
		teamId: TeamId,
	): TeamResult<ExternalBinding> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val key = externalKey(provider, externalId)
		val existing = externalBindings[key]
		if (existing != null && existing.teamId != teamId && existing.status != ExternalBindingStatus.UNBOUND) {
			return TeamResult.Failure(TeamErrorCode.EXTERNAL_BINDING_CONFLICT)
		}
		val binding = ExternalBinding(provider, externalId, teamId, ExternalBindingStatus.ACTIVE, (existing?.revision ?: 0) + 1, now())
		externalBindings[key] = binding
		persist()
		return TeamResult.Success(binding, team.revision)
	}

	fun pauseExternalBinding(actorId: UUID, provider: ResourceLocation, externalId: String): TeamResult<ExternalBinding> {
		val key = externalKey(provider, externalId)
		val binding = externalBindings[key] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		val team = teams[binding.teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		val paused = binding.copy(status = ExternalBindingStatus.PAUSED, revision = binding.revision + 1)
		externalBindings[key] = paused
		persist()
		return TeamResult.Success(paused, team.revision)
	}

	fun registerRole(role: RoleDefinition): RoleDefinition {
		roles[role.key] = role
		persist()
		return role
	}

	fun assignRole(
		actorId: UUID,
		teamId: TeamId,
		playerId: UUID,
		role: ResourceLocation,
		scope: String,
		expiresAt: Long,
	): TeamResult<RoleBinding> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (activeMemberships(playerId).none { it.teamId == teamId }) return TeamResult.Failure(TeamErrorCode.NOT_MEMBER)
		val binding = RoleBinding(UUID.randomUUID(), teamId, playerId, role, scope, expiresAt, true)
		roleBindings[binding.id] = binding
		appendAudit(actorId, teamId.asString(), "gtpm:role/assign", "APPLIED", role.toString(), team.revision)
		persist()
		return TeamResult.Success(binding, team.revision)
	}

	fun createDepartment(
		actorId: UUID,
		teamId: TeamId,
		name: String,
		parentId: UUID?,
	): TeamResult<DepartmentRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (name.isBlank() || name.any(Char::isISOControl)) return TeamResult.Failure(TeamErrorCode.INVALID_NAME)
		if (parentId != null) {
			val parent = departments[parentId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
			if (parent.teamId != teamId || createsDepartmentCycle(parentId, null)) {
				return TeamResult.Failure(TeamErrorCode.ACCESS_DENIED)
			}
		}
		val department = DepartmentRecord(UUID.randomUUID(), teamId, name.trim(), Optional.ofNullable(parentId), 0)
		departments[department.id] = department
		appendAudit(actorId, teamId.asString(), "gtpm:organization/department_create", "APPLIED", name, team.revision)
		persist()
		return TeamResult.Success(department, team.revision)
	}

	fun createPosition(
		actorId: UUID,
		teamId: TeamId,
		departmentId: UUID?,
		name: String,
		permissions: List<ResourceLocation>,
	): TeamResult<PositionRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (name.isBlank() || name.any(Char::isISOControl)) return TeamResult.Failure(TeamErrorCode.INVALID_NAME)
		if (departmentId != null && departments[departmentId]?.teamId != teamId) {
			return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		}
		val position = PositionRecord(
			UUID.randomUUID(),
			teamId,
			Optional.ofNullable(departmentId),
			name.trim(),
			permissions.toList(),
			0,
		)
		positions[position.id] = position
		persist()
		return TeamResult.Success(position, team.revision)
	}

	fun assignPosition(
		actorId: UUID,
		teamId: TeamId,
		playerId: UUID,
		positionId: UUID,
	): TeamResult<AssignmentRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != actorId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (activeMemberships(playerId).none { it.teamId == teamId }) return TeamResult.Failure(TeamErrorCode.NOT_MEMBER)
		val position = positions[positionId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (position.teamId != teamId) return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		val assignment = AssignmentRecord(
			UUID.randomUUID(), teamId, playerId, Optional.of(positionId), position.departmentId, true, 0,
		)
		assignments[assignment.id] = assignment
		persist()
		return TeamResult.Success(assignment, team.revision)
	}

	fun submitApproval(
		requesterId: UUID,
		teamId: TeamId,
		requestType: ResourceLocation,
		payload: String,
		expectedRevision: Long,
	): TeamResult<ApprovalRequestRecord> {
		val team = teams[teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.status != TeamStatus.ACTIVE) return TeamResult.Failure(TeamErrorCode.TEAM_ARCHIVED)
		if (activeMemberships(requesterId).none { it.teamId == teamId }) return TeamResult.Failure(TeamErrorCode.NOT_MEMBER)
		if (team.revision != expectedRevision) return TeamResult.Failure(TeamErrorCode.STALE_REVISION)
		val request = ApprovalRequestRecord(
			UUID.randomUUID(), teamId, requesterId, requestType, payload, expectedRevision,
			ApprovalStatus.PENDING, Optional.empty(), now(), now(),
		)
		approvals[request.id] = request
		persist()
		return TeamResult.Success(request, team.revision)
	}

	fun decideApproval(
		reviewerId: UUID,
		requestId: UUID,
		approved: Boolean,
	): TeamResult<ApprovalRequestRecord> {
		val request = approvals[requestId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		val team = teams[request.teamId] ?: return TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
		if (team.leader.orElse(null) != reviewerId) return TeamResult.Failure(TeamErrorCode.LEADER_REQUIRED)
		if (request.status != ApprovalStatus.PENDING) return TeamResult.Failure(TeamErrorCode.ACCESS_DENIED)
		val decided = request.withDecision(if (approved) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED, reviewerId, now())
		approvals[requestId] = decided
		appendAudit(reviewerId, team.id.asString(), "gtpm:approval/decide", if (approved) "APPROVED" else "REJECTED", request.requestType.toString(), team.revision)
		persist()
		return TeamResult.Success(decided, team.revision)
	}

	fun registerAsset(asset: AssetSummary) {
		assets["${asset.provider}|${asset.instanceId}"] = asset
		persist()
	}

	fun unregisterAsset(provider: ResourceLocation, instanceId: String) {
		if (assets.remove("$provider|$instanceId") != null) persist()
	}

	fun assetsFor(owner: OwnerRef): ObjectList<AssetSummary> {
		val result = ObjectArrayList<AssetSummary>()
		for (asset in assets.values) if (asset.owner == owner) result.add(asset)
		return ObjectLists.unmodifiable(result)
	}

	fun auditPage(limit: Int): ObjectList<AuditRecord> {
		val result = ObjectArrayList<AuditRecord>()
		val start = (audits.size - limit.coerceAtLeast(0)).coerceAtLeast(0)
		for (index in start until audits.size) result.add(audits[index])
		return ObjectLists.unmodifiable(result)
	}

	private fun canAccessTeamMachine(actorId: UUID, teamId: TeamId, breaking: Boolean): Boolean {
		val team = teams[teamId] ?: return false
		if (team.status != TeamStatus.ACTIVE) return false
		val membership = activeMemberships(actorId).singleOrNull { it.teamId == teamId } ?: return false
		return when {
			membership.kind == MembershipKind.PRIMARY && !breaking -> true
			membership.kind == MembershipKind.PRIMARY -> team.leader.orElse(null) == actorId
			breaking -> team.partTimeCanBreakMachines
			else -> team.partTimeCanUseMachines
		}
	}

	private fun hasGrant(actorId: UUID, teamId: TeamId, action: MachineAction): Boolean {
		val permission = GTPM_PERMISSION_PREFIX + action.name.lowercase()
		return grants.values.any {
			it.playerId == actorId && it.teamId == teamId && it.permission.toString() == permission && it.isEffective(now())
		}
	}

	private fun validateWorkContext(playerId: UUID, owner: OwnerRef) {
		when (owner) {
			is OwnerRef.Player -> require(owner.playerId == playerId) {
				"A player can only select their own personal context"
			}

			is OwnerRef.Team -> require(canAccessTeamMachine(playerId, owner.teamId, false)) {
				"Player cannot represent this team"
			}

			is OwnerRef.System -> require(false) {
				"System work contexts are not selectable by players"
			}
		}
	}

	private fun addMembership(membership: MembershipRecord) {
		check(memberships.put(membership.id, membership) == null) {
			"Duplicate membership id " + membership.id
		}
		membershipIdsByPlayer.getOrPut(membership.playerId) { ObjectOpenHashSet() }.add(membership.id)
		membershipIdsByTeam.getOrPut(membership.teamId) { ObjectOpenHashSet() }.add(membership.id)
	}

	private fun activeMemberships(playerId: UUID): List<MembershipRecord> = membershipIdsByPlayer[playerId].orEmpty()
		.asSequence()
		.map { memberships[it] ?: error("Missing membership " + it) }
		.filter { it.status == MembershipStatus.ACTIVE }
		.toList()

	private fun activeMembershipsForTeam(teamId: TeamId): List<MembershipRecord> = membershipIdsByTeam[teamId].orEmpty()
		.asSequence()
		.map { memberships[it] ?: error("Missing membership " + it) }
		.filter { it.status == MembershipStatus.ACTIVE }
		.toList()

	private fun requireActiveTeam(teamId: TeamId): TeamRecord {
		val team = teams[teamId] ?: error("Unknown team " + teamId)
		require(team.status == TeamStatus.ACTIVE) { "Team is archived" }
		return team
	}

	private fun rebuildIndexes() {
		val state = savedData.state()
		for (team in state.teams) {
			check(teams.put(team.id, team) == null) { "Duplicate team id " + team.id }
		}
		for (membership in state.memberships) {
			check(memberships.put(membership.id, membership) == null) {
				"Duplicate membership id " + membership.id
			}
			check(teams.containsKey(membership.teamId)) {
				"Membership references unknown team " + membership.teamId
			}
			membershipIdsByPlayer.getOrPut(membership.playerId) { ObjectOpenHashSet() }.add(membership.id)
			membershipIdsByTeam.getOrPut(membership.teamId) { ObjectOpenHashSet() }.add(membership.id)
		}
		for (context in state.workContexts) {
			if (context.owner is OwnerRef.Team && !teams.containsKey(context.owner.teamId)) continue
			workContexts[context.playerId] = context
		}
		for (invitation in state.invitations) invitations[invitation.id] = invitation
		for (binding in state.externalBindings) {
			externalBindings[externalKey(binding.provider, binding.externalId)] = binding
		}
		for (grant in state.grants) grants[grant.id] = grant
		for (link in state.groupLinks) groupLinks[link.id] = link
		for (member in state.allianceMembers) {
			allianceMembers["${member.alliance}|${member.teamId.asString()}"] = member
		}
		for (role in state.roles) roles[role.key] = role
		for (binding in state.roleBindings) roleBindings[binding.id] = binding
		for (department in state.departments) departments[department.id] = department
		for (position in state.positions) positions[position.id] = position
		for (assignment in state.assignments) assignments[assignment.id] = assignment
		for (approval in state.approvals) approvals[approval.id] = approval
		for (asset in state.assets) assets["${asset.provider}|${asset.instanceId}"] = asset
		audits.addAll(state.audits)
		while (audits.size > MAX_AUDIT_RECORDS) audits.removeAt(0)
	}

	private fun persist() {
		val teamValues = ObjectArrayList<TeamRecord>()
		teamValues.addAll(teams.values)
		val membershipValues = ObjectArrayList<MembershipRecord>()
		membershipValues.addAll(memberships.values)
		val contextValues = ObjectArrayList<WorkContextRecord>()
		contextValues.addAll(workContexts.values)
		val invitationValues = ObjectArrayList<InvitationRecord>()
		invitationValues.addAll(invitations.values)
		val bindingValues = ObjectArrayList<ExternalBinding>()
		bindingValues.addAll(externalBindings.values)
		val grantValues = ObjectArrayList<TeamGrant>()
		grantValues.addAll(grants.values)
		val groupValues = ObjectArrayList<GroupLink>()
		groupValues.addAll(groupLinks.values)
		val allianceValues = ObjectArrayList<AllianceMember>()
		allianceValues.addAll(allianceMembers.values)
		val roleValues = ObjectArrayList<RoleDefinition>()
		roleValues.addAll(roles.values)
		val roleBindingValues = ObjectArrayList<RoleBinding>()
		roleBindingValues.addAll(roleBindings.values)
		val departmentValues = ObjectArrayList<DepartmentRecord>()
		departmentValues.addAll(departments.values)
		val positionValues = ObjectArrayList<PositionRecord>()
		positionValues.addAll(positions.values)
		val assignmentValues = ObjectArrayList<AssignmentRecord>()
		assignmentValues.addAll(assignments.values)
		val approvalValues = ObjectArrayList<ApprovalRequestRecord>()
		approvalValues.addAll(approvals.values)
		val assetValues = ObjectArrayList<AssetSummary>()
		assetValues.addAll(assets.values)
		val auditValues = ObjectArrayList<AuditRecord>()
		auditValues.addAll(audits)
		savedData.replaceState(
			TeamPersistentState(
				teams = teamValues,
				memberships = membershipValues,
				workContexts = contextValues,
				invitations = invitationValues,
				externalBindings = bindingValues,
				grants = grantValues,
				groupLinks = groupValues,
				allianceMembers = allianceValues,
				roles = roleValues,
				roleBindings = roleBindingValues,
				departments = departmentValues,
				positions = positionValues,
				assignments = assignmentValues,
				approvals = approvalValues,
				assets = assetValues,
				audits = auditValues,
			),
		)
	}

	private fun now(): Long = Util.getMillis()

	private fun isValidName(name: String): Boolean = name.isNotEmpty() &&
		name.length <= MAX_TEAM_NAME_LENGTH && name.none(Char::isISOControl)

	private fun externalKey(provider: ResourceLocation, externalId: String): String = "$provider|$externalId"

	private fun createsDepartmentCycle(parentId: UUID, movingId: UUID?): Boolean {
		var current: UUID? = parentId
		while (current != null) {
			if (current == movingId) return true
			current = departments[current]?.parentId?.orElse(null)
		}
		return false
	}

	private fun appendAudit(actorId: UUID, subject: String, action: String, result: String, reason: String, revision: Long) {
		val key = ResourceLocation.tryParse(action) ?: GTPM.id("unknown")
		audits.add(AuditRecord(UUID.randomUUID(), actorId, subject, key, result, reason, now(), revision))
		while (audits.size > MAX_AUDIT_RECORDS) audits.removeAt(0)
	}

	companion object {
		private const val MAX_TEAM_NAME_LENGTH = 32
		private const val MAX_AUDIT_RECORDS = 4096
		private const val GTPM_PERMISSION_PREFIX = "gtpm:machine/"
		private val services = Object2ObjectOpenHashMap<MinecraftServer, TeamService>()

		@JvmStatic
		fun get(server: MinecraftServer): TeamService = services.getOrPut(server) {
			TeamService(TeamSavedData.getOrCreate(server.overworld()))
		}

		@JvmStatic
		fun start(server: MinecraftServer) {
			get(server)
		}

		@JvmStatic
		fun stop(server: MinecraftServer) {
			services.remove(server)
		}
	}
}
