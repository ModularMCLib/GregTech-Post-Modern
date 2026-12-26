package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.MembershipKind
import com.modularmc.gtpm.api.team.MembershipRecord
import com.modularmc.gtpm.api.team.MembershipStatus
import com.modularmc.gtpm.api.team.OwnerRef
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.TeamStatus
import com.modularmc.gtpm.api.team.WorkContextRecord

import net.minecraft.Util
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

    init {
        rebuildIndexes()
    }

    fun findTeam(id: TeamId): Optional<TeamRecord> = Optional.ofNullable(teams[id])

    fun primaryTeam(playerId: UUID): Optional<TeamId> =
        activeMemberships(playerId).firstOrNull { it.kind == MembershipKind.PRIMARY }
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

    fun workContext(playerId: UUID): WorkContextRecord =
        workContexts[playerId] ?: WorkContextRecord.personal(playerId)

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

    fun setWorkContext(playerId: UUID, owner: OwnerRef, expectedRevision: Long): WorkContextRecord {
        val current = workContext(playerId)
        require(current.revision == expectedRevision) { "Work context revision is stale" }
        validateWorkContext(playerId, owner)
        val next = WorkContextRecord(playerId, owner, current.revision + 1)
        workContexts[playerId] = next
        persist()
        return next
    }

    fun defaultOwner(playerId: UUID): OwnerRef =
        primaryTeam(playerId).orElse(null)?.let(OwnerRef::Team) ?: OwnerRef.Player(playerId)

    fun canAccessMachine(actorId: UUID, owner: OwnerRef, breaking: Boolean): Boolean = when (owner) {
        is OwnerRef.Player -> owner.playerId == actorId
        is OwnerRef.Team -> canAccessTeamMachine(actorId, owner.teamId, breaking)
        is OwnerRef.System -> false
    }

    fun setPartTimeMachinePolicy(actorId: UUID, teamId: TeamId, canUse: Boolean, canBreak: Boolean) {
        val team = requireActiveTeam(teamId)
        require(team.leader.orElse(null) == actorId) { "Only the team leader can change the machine policy" }
        teams[teamId] = team.withPolicy(canUse, canBreak, team.revision + 1)
        persist()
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

    private fun activeMemberships(playerId: UUID): List<MembershipRecord> =
        membershipIdsByPlayer[playerId].orEmpty()
            .asSequence()
            .map { memberships[it] ?: error("Missing membership " + it) }
            .filter { it.status == MembershipStatus.ACTIVE }
            .toList()

    private fun activeMembershipsForTeam(teamId: TeamId): List<MembershipRecord> =
        membershipIdsByTeam[teamId].orEmpty()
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
    }

    private fun persist() {
        val teamValues = ObjectArrayList<TeamRecord>()
        teamValues.addAll(teams.values)
        val membershipValues = ObjectArrayList<MembershipRecord>()
        membershipValues.addAll(memberships.values)
        val contextValues = ObjectArrayList<WorkContextRecord>()
        contextValues.addAll(workContexts.values)
        savedData.replaceState(TeamPersistentState(teamValues, membershipValues, contextValues))
    }

    private fun now(): Long = Util.getMillis()

    companion object {
        private const val MAX_TEAM_NAME_LENGTH = 32
        private val services = Object2ObjectOpenHashMap<MinecraftServer, TeamService>()

        @JvmStatic
        fun get(server: MinecraftServer): TeamService =
            services.getOrPut(server) {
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
