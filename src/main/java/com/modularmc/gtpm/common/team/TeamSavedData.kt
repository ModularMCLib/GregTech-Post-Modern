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

import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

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

	@SaveField internal val archiveAccess = Object2ObjectOpenHashMap<String, Long>()

	@SaveField internal val archivedSolo = ObjectOpenHashSet<TeamId>()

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

	@SaveField internal val requestedAssets = Object2ObjectOpenHashMap<UUID, Object2ObjectOpenHashMap<String, Long>>()

	@SaveField internal val rules = Object2ObjectOpenHashMap<String, Rule>()

	@SaveField internal val alliances = Object2ObjectOpenHashMap<ResourceLocation, TeamId>()

	@SaveField internal val shares = ObjectOpenHashSet<String>()

	@SaveField internal val locations = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val assetPlans = Object2ObjectOpenHashMap<String, String>()

	@SaveField internal val offers = Object2ObjectOpenHashMap<String, OwnerRef>()

	@SaveField internal val categories = Object2ObjectOpenHashMap<String, String>()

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

	companion object {
		private const val DATA_NAME = "gtpm_team_data"

		init {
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

		private val FACTORY = SavedData.Factory(
			::TeamSavedData,
			{ tag, provider -> TeamSavedData().apply { loadFields(tag, provider) } },
		)

		@JvmStatic
		fun getOrCreate(level: ServerLevel): TeamSavedData = level.server.overworld().dataStorage.computeIfAbsent(FACTORY, DATA_NAME)
	}
}
