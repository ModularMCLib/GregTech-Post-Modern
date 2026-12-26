package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData
import com.modularmc.gtpm.api.team.AllianceMember
import com.modularmc.gtpm.api.team.ApprovalRequestRecord
import com.modularmc.gtpm.api.team.ArchivePolicy
import com.modularmc.gtpm.api.team.AssetSummary
import com.modularmc.gtpm.api.team.AssignmentRecord
import com.modularmc.gtpm.api.team.AuditRecord
import com.modularmc.gtpm.api.team.DepartmentRecord
import com.modularmc.gtpm.api.team.ExternalBinding
import com.modularmc.gtpm.api.team.GroupLink
import com.modularmc.gtpm.api.team.InvitationRecord
import com.modularmc.gtpm.api.team.MembershipRecord
import com.modularmc.gtpm.api.team.OwnerRef
import com.modularmc.gtpm.api.team.PositionRecord
import com.modularmc.gtpm.api.team.ResearchSharing
import com.modularmc.gtpm.api.team.RoleBinding
import com.modularmc.gtpm.api.team.RoleDefinition
import com.modularmc.gtpm.api.team.TeamGrant
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.WorkContextRecord

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

internal data class TeamPersistentState(
	val teams: List<TeamRecord>,
	val memberships: List<MembershipRecord>,
	val workContexts: List<WorkContextRecord>,
	val invitations: List<InvitationRecord> = emptyList(),
	val externalBindings: List<ExternalBinding> = emptyList(),
	val grants: List<TeamGrant> = emptyList(),
	val groupLinks: List<GroupLink> = emptyList(),
	val allianceMembers: List<AllianceMember> = emptyList(),
	val roles: List<RoleDefinition> = emptyList(),
	val roleBindings: List<RoleBinding> = emptyList(),
	val departments: List<DepartmentRecord> = emptyList(),
	val positions: List<PositionRecord> = emptyList(),
	val assignments: List<AssignmentRecord> = emptyList(),
	val approvals: List<ApprovalRequestRecord> = emptyList(),
	val assets: List<AssetSummary> = emptyList(),
	val audits: List<AuditRecord> = emptyList(),
) {
	companion object {
		@JvmField
		val CODEC: Codec<TeamPersistentState> = RecordCodecBuilder.create { instance ->
			instance.group(
				TeamRecord.CODEC.listOf().optionalFieldOf("teams", emptyList())
					.forGetter(TeamPersistentState::teams),
				MembershipRecord.CODEC.listOf().optionalFieldOf("memberships", emptyList())
					.forGetter(TeamPersistentState::memberships),
				WorkContextRecord.CODEC.listOf().optionalFieldOf("work_contexts", emptyList())
					.forGetter(TeamPersistentState::workContexts),
				InvitationRecord.CODEC.listOf().optionalFieldOf("invitations", emptyList())
					.forGetter(TeamPersistentState::invitations),
				ExternalBinding.CODEC.listOf().optionalFieldOf("external_bindings", emptyList())
					.forGetter(TeamPersistentState::externalBindings),
				TeamGrant.CODEC.listOf().optionalFieldOf("grants", emptyList())
					.forGetter(TeamPersistentState::grants),
				GroupLink.CODEC.listOf().optionalFieldOf("group_links", emptyList())
					.forGetter(TeamPersistentState::groupLinks),
				AllianceMember.CODEC.listOf().optionalFieldOf("alliance_members", emptyList())
					.forGetter(TeamPersistentState::allianceMembers),
				RoleDefinition.CODEC.listOf().optionalFieldOf("roles", emptyList())
					.forGetter(TeamPersistentState::roles),
				RoleBinding.CODEC.listOf().optionalFieldOf("role_bindings", emptyList())
					.forGetter(TeamPersistentState::roleBindings),
				DepartmentRecord.CODEC.listOf().optionalFieldOf("departments", emptyList())
					.forGetter(TeamPersistentState::departments),
				PositionRecord.CODEC.listOf().optionalFieldOf("positions", emptyList())
					.forGetter(TeamPersistentState::positions),
				AssignmentRecord.CODEC.listOf().optionalFieldOf("assignments", emptyList())
					.forGetter(TeamPersistentState::assignments),
				ApprovalRequestRecord.CODEC.listOf().optionalFieldOf("approvals", emptyList())
					.forGetter(TeamPersistentState::approvals),
				AssetSummary.CODEC.listOf().optionalFieldOf("assets", emptyList())
					.forGetter(TeamPersistentState::assets),
				AuditRecord.CODEC.listOf().optionalFieldOf("audits", emptyList())
					.forGetter(TeamPersistentState::audits),
			).apply(instance, ::TeamPersistentState)
		}
	}
}

class TeamSavedData private constructor() : ManagedSavedData() {
	@SaveField internal val teams = Object2ObjectOpenHashMap<TeamId, TeamRecord>()

	@SaveField internal val memberships = Object2ObjectOpenHashMap<UUID, MembershipRecord>()

	@SaveField internal val workContexts = Object2ObjectOpenHashMap<UUID, WorkContextRecord>()

	@SaveField internal val invitations = Object2ObjectOpenHashMap<UUID, InvitationRecord>()

	@SaveField internal val externalBindings = Object2ObjectOpenHashMap<String, ExternalBinding>()

	@SaveField internal val grants = Object2ObjectOpenHashMap<UUID, TeamGrant>()

	@SaveField internal val groupLinks = Object2ObjectOpenHashMap<UUID, GroupLink>()

	@SaveField internal val allianceMembers = Object2ObjectOpenHashMap<String, AllianceMember>()

	@SaveField internal val roles = Object2ObjectOpenHashMap<ResourceLocation, RoleDefinition>()

	@SaveField internal val roleBindings = Object2ObjectOpenHashMap<UUID, RoleBinding>()

	@SaveField internal val departments = Object2ObjectOpenHashMap<UUID, DepartmentRecord>()

	@SaveField internal val positions = Object2ObjectOpenHashMap<UUID, PositionRecord>()

	@SaveField internal val assignments = Object2ObjectOpenHashMap<UUID, AssignmentRecord>()

	@SaveField internal val approvals = Object2ObjectOpenHashMap<UUID, ApprovalRequestRecord>()

	@SaveField internal val assets = Object2ObjectOpenHashMap<String, AssetSummary>()

	@SaveField internal val audits = ObjectArrayList<AuditRecord>()

	@SaveField internal val bans = ObjectOpenHashSet<String>()

	@SaveField internal val exclusions = ObjectOpenHashSet<String>()

	@SaveField internal val archiveViewers = ObjectOpenHashSet<String>()

	@SaveField internal val externalFacts = Object2ObjectOpenHashMap<String, Object2ObjectOpenHashMap<UUID, String>>()

	@SaveField internal val externalNames = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val externalRevisions = Object2ObjectOpenHashMap<String, Long>()

	@SaveField internal val externalLeaders = Object2ObjectOpenHashMap<String, UUID>()

	@SaveField internal val rejectedLeaders = Object2ObjectOpenHashMap<String, UUID>()

	@SaveField internal val archiveBindings = Object2ObjectOpenHashMap<TeamId, ArchiveBinding>()
	internal val verified = ObjectOpenHashSet<String>()

	@SaveField internal val projects = Object2ObjectOpenHashMap<UUID, TeamId>()

	@SaveField internal val projectNames = Object2ObjectOpenHashMap<UUID, String>()

	@SaveField internal val participants = Object2ObjectOpenHashMap<UUID, ObjectOpenHashSet<UUID>>()

	@SaveField internal val benefits = Object2ObjectOpenHashMap<String, Boolean>()

	@SaveField internal val reviewers = ObjectOpenHashSet<String>()

	@SaveField internal val quorum = Object2ObjectOpenHashMap<TeamId, Int>()

	@SaveField internal val execution = Object2ObjectOpenHashMap<UUID, Execution>()

	@SaveField internal val votes = Object2ObjectOpenHashMap<UUID, ObjectOpenHashSet<UUID>>()

	@SaveField internal val policyAtRequest = Object2ObjectOpenHashMap<UUID, String>()

	@SaveField internal val rules = Object2ObjectOpenHashMap<String, Rule>()

	@SaveField internal val alliances = Object2ObjectOpenHashMap<ResourceLocation, TeamId>()

	@SaveField internal val shares = ObjectOpenHashSet<String>()

	@SaveField internal val locations = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val assetPlans = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val offers = Object2ObjectOpenHashMap<String, OwnerRef>()

	@SaveField internal val categories = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val archiveResources = ObjectOpenHashSet<String>()

	@SaveField internal val portRules = Object2ObjectOpenHashMap<String, Object2ObjectOpenHashMap<String, Boolean>>()

	@SaveField internal val researchPolicy = Object2ObjectOpenHashMap<TeamId, ResearchSharing>()

	@SaveField internal val researchScope = Object2ObjectOpenHashMap<TeamId, UUID>()

	@SaveField internal val researchReceipts = Object2ObjectOpenHashMap<UUID, String>()

	@SaveField internal val researchAwards = Object2ObjectOpenHashMap<UUID, ObjectOpenHashSet<UUID>>()

	@SaveField internal val archiveJobs = Object2ObjectOpenHashMap<UUID, TeamId>()

	@SaveField internal val jobProviders = Object2ObjectOpenHashMap<UUID, ResourceLocation>()

	@SaveField internal val jobPolicies = Object2ObjectOpenHashMap<UUID, ArchivePolicy>()

	@SaveField internal val jobResults = Object2ObjectOpenHashMap<UUID, String>()

	@SaveField internal val extensionFields = Object2ObjectOpenHashMap<String, ByteArray>()

	@SaveField internal val completed = Object2ObjectOpenHashMap<UUID, String>()

	@SaveField internal val counters = Object2ObjectOpenHashMap<String, Long>()

	@SaveField internal val codes = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal var sequence = 0L

	internal val directory by lazy(LazyThreadSafetyMode.NONE) { TeamDirectory(this) }

	// Read the original combined field once. New saves keep independent domains.
	@SaveField(nbtKey = "team_state")
	private var legacy: TeamPersistentState? = null

	private constructor(tag: CompoundTag, registries: HolderLookup.Provider) : this() {
		loadFields(tag, registries)
		legacy?.let(::importLegacy)
		legacy = null
	}

	private fun importLegacy(state: TeamPersistentState) {
		for (team in state.teams) {
			check(teams.put(team.id, team) == null) { "Duplicate team id " + team.id }
		}
		for (membership in state.memberships) {
			check(memberships.put(membership.id, membership) == null) {
				"Duplicate membership id " + membership.id
			}
		}
		for (context in state.workContexts) {
			if (context.owner is OwnerRef.Team && !teams.containsKey(context.owner.teamId)) continue
			workContexts[context.playerId] = context
		}
		for (invitation in state.invitations) invitations[invitation.id] = invitation
		for (binding in state.externalBindings) {
			externalBindings["${binding.provider}|${binding.externalId}"] = binding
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
		while (audits.size > 4096) audits.removeAt(0)
	}

	companion object {
		private const val DATA_NAME = "gtpm_team_data"

		init {
			FieldCodecs.register(TeamPersistentState::class.java, TeamPersistentState.CODEC)
			FieldCodecs.register(TeamRecord::class.java, TeamRecord.CODEC)
			FieldCodecs.register(MembershipRecord::class.java, MembershipRecord.CODEC)
			FieldCodecs.register(WorkContextRecord::class.java, WorkContextRecord.CODEC)
			FieldCodecs.register(InvitationRecord::class.java, InvitationRecord.CODEC)
			FieldCodecs.register(ExternalBinding::class.java, ExternalBinding.CODEC)
			FieldCodecs.register(TeamGrant::class.java, TeamGrant.CODEC)
			FieldCodecs.register(GroupLink::class.java, GroupLink.CODEC)
			FieldCodecs.register(AllianceMember::class.java, AllianceMember.CODEC)
			FieldCodecs.register(RoleDefinition::class.java, RoleDefinition.CODEC)
			FieldCodecs.register(RoleBinding::class.java, RoleBinding.CODEC)
			FieldCodecs.register(DepartmentRecord::class.java, DepartmentRecord.CODEC)
			FieldCodecs.register(PositionRecord::class.java, PositionRecord.CODEC)
			FieldCodecs.register(AssignmentRecord::class.java, AssignmentRecord.CODEC)
			FieldCodecs.register(ApprovalRequestRecord::class.java, ApprovalRequestRecord.CODEC)
			FieldCodecs.register(AssetSummary::class.java, AssetSummary.CODEC)
			FieldCodecs.register(AuditRecord::class.java, AuditRecord.CODEC)
		}

		@JvmStatic
		fun getOrCreate(level: ServerLevel): TeamSavedData = level.dataStorage.computeIfAbsent(
			SavedData.Factory(
				{ TeamSavedData() },
				{ tag, provider -> TeamSavedData(tag, provider) },
			),
			DATA_NAME,
		)
	}
}
