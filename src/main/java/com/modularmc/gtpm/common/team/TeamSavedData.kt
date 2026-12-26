package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData
import com.modularmc.gtpm.api.team.MembershipRecord
import com.modularmc.gtpm.api.team.ExternalBinding
import com.modularmc.gtpm.api.team.GroupLink
import com.modularmc.gtpm.api.team.AllianceMember
import com.modularmc.gtpm.api.team.AssignmentRecord
import com.modularmc.gtpm.api.team.ApprovalRequestRecord
import com.modularmc.gtpm.api.team.AssetSummary
import com.modularmc.gtpm.api.team.AuditRecord
import com.modularmc.gtpm.api.team.DepartmentRecord
import com.modularmc.gtpm.api.team.InvitationRecord
import com.modularmc.gtpm.api.team.PositionRecord
import com.modularmc.gtpm.api.team.RoleBinding
import com.modularmc.gtpm.api.team.RoleDefinition
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.TeamGrant
import com.modularmc.gtpm.api.team.WorkContextRecord

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder

data class TeamPersistentState(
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

		@JvmStatic
		fun empty(): TeamPersistentState = TeamPersistentState(emptyList(), emptyList(), emptyList())
	}
}

class TeamSavedData private constructor() : ManagedSavedData() {
	@SaveField(nbtKey = "team_state")
	private var state: TeamPersistentState = TeamPersistentState.empty()

	private constructor(tag: CompoundTag, registries: HolderLookup.Provider) : this() {
		loadFields(tag, registries)
	}

	fun state(): TeamPersistentState = state

	fun replaceState(value: TeamPersistentState) {
		if (state == value) return
		state = value
	}

	companion object {
		private const val DATA_NAME = "gtpm_team_data"

		init {
			FieldCodecs.register(TeamPersistentState::class.java, TeamPersistentState.CODEC)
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
