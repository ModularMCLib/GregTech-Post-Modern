package com.modularmc.gtpm.api.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.FieldCodecs

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.core.UUIDUtil
import net.minecraft.resources.ResourceLocation

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder

import java.util.Optional
import java.util.UUID

private inline fun <reified E : Enum<E>> enumCodec(): Codec<E> = Codec.STRING.comapFlatMap(
	{ value ->
		try {
			DataResult.success(enumValueOf<E>(value))
		} catch (_: IllegalArgumentException) {
			DataResult.error { "Unknown ${E::class.java.simpleName}: $value" }
		}
	},
	Enum<E>::name,
)

// Shared states such as ACTIVE are translated once for enums, audit results and asset records.
internal const val TEAM_VALUE = "gtpm.tooltip.team.value"

@TransPrefix(namePrefix = TEAM_VALUE)
enum class TeamStatus {
	@EnumEnUS("Active")
	@EnumZhCN("有效")
	ACTIVE,

	@EnumEnUS("Archived")
	@EnumZhCN("已归档")
	ARCHIVED,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class MembershipKind {
	@EnumEnUS("Primary")
	@EnumZhCN("主职")
	PRIMARY,

	@EnumEnUS("Part-time")
	@EnumZhCN("兼职")
	PART_TIME,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class MembershipStatus {
	ACTIVE,

	@EnumEnUS("Suspended")
	@EnumZhCN("暂停")
	SUSPENDED,

	@EnumEnUS("Ended")
	@EnumZhCN("已结束")
	ENDED,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class JoinPolicy {
	@EnumEnUS("Open")
	@EnumZhCN("开放加入")
	OPEN,

	@EnumEnUS("Approval required")
	@EnumZhCN("需审批")
	APPROVAL,

	@EnumEnUS("Invite only")
	@EnumZhCN("仅限邀请")
	INVITE_ONLY,

	@EnumEnUS("Closed")
	@EnumZhCN("关闭加入")
	CLOSED,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class TeamVisibility {
	@EnumEnUS("Public")
	@EnumZhCN("公开")
	PUBLIC,

	@EnumEnUS("Discoverable")
	@EnumZhCN("可发现")
	DISCOVERABLE,

	@EnumEnUS("Private")
	@EnumZhCN("私有")
	PRIVATE,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class InvitationStatus {
	PENDING,

	@EnumEnUS("Accepted")
	@EnumZhCN("已接受")
	ACCEPTED,

	@EnumEnUS("Declined")
	@EnumZhCN("已拒绝")
	DECLINED,
	EXPIRED,

	@EnumEnUS("Revoked")
	@EnumZhCN("已撤销")
	REVOKED,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ExternalBindingStatus {
	ACTIVE,

	@EnumEnUS("Paused")
	@EnumZhCN("已暂停")
	PAUSED,
	ARCHIVED,

	@EnumEnUS("Unbound")
	@EnumZhCN("已解绑")
	UNBOUND,
}

internal const val TEAM_ERROR = "gtpm.tooltip.team.error"

@TransPrefix(namePrefix = TEAM_ERROR)
enum class TeamErrorCode {
	@EnumEnUS("Data changed. Refresh and try again.")
	@EnumZhCN("记录已更新，请刷新后重试")
	STALE_REVISION,

	@EnumEnUS("Team unavailable")
	@EnumZhCN("团队不存在或不可见")
	TEAM_NOT_FOUND,

	@EnumEnUS("This team is archived")
	@EnumZhCN("团队已归档")
	TEAM_ARCHIVED,

	@EnumEnUS("Enter a valid name")
	@EnumZhCN("名称无效")
	INVALID_NAME,

	@EnumEnUS("This team name is taken")
	@EnumZhCN("团队名称已被使用")
	NAME_ALREADY_USED,

	@EnumEnUS("Already a member or awaiting a decision")
	@EnumZhCN("已经加入或正在等待处理")
	ALREADY_MEMBER,

	@EnumEnUS("No active membership")
	@EnumZhCN("没有有效成员资格")
	NOT_MEMBER,

	@EnumEnUS("Leave your current primary team first")
	@EnumZhCN("请先退出当前主职团队")
	PRIMARY_ALREADY_ASSIGNED,

	@EnumEnUS("Primary membership required")
	@EnumZhCN("需要主职资格")
	PRIMARY_REQUIRED,

	@EnumEnUS("Only the team leader can do this")
	@EnumZhCN("需要队长权限")
	LEADER_REQUIRED,

	@EnumEnUS("Transfer leadership before leaving")
	@EnumZhCN("请先移交队长")
	LEADER_CANNOT_LEAVE,

	@EnumEnUS("The candidate cannot lead this team")
	@EnumZhCN("候选人不符合交接条件")
	LEADERSHIP_TARGET_INVALID,

	@EnumEnUS("Invitation or application unavailable")
	@EnumZhCN("邀请或申请不存在")
	INVITE_NOT_FOUND,

	@EnumEnUS("Invitation or application expired")
	@EnumZhCN("邀请或申请已过期")
	INVITE_EXPIRED,

	@EnumEnUS("This request has already been handled")
	@EnumZhCN("邀请或申请已处理")
	INVITE_REVOKED,

	@EnumEnUS("You cannot build for this owner")
	@EnumZhCN("当前无权代表该主体建造")
	INVALID_WORK_CONTEXT,

	@EnumEnUS("Permission denied")
	@EnumZhCN("无权执行该操作")
	ACCESS_DENIED,

	@EnumEnUS("One of these teams is already bound")
	@EnumZhCN("其中一个团队已绑定")
	EXTERNAL_BINDING_CONFLICT,

	@EnumEnUS("Check the operation arguments")
	@EnumZhCN("操作参数无效")
	INVALID_ARGUMENT,

	@EnumEnUS("Unknown operation")
	@EnumZhCN("未知操作")
	UNKNOWN_OPERATION,

	@EnumEnUS("This operation conflicts with the current state")
	@EnumZhCN("操作与当前状态冲突")
	CONFLICT,

	@EnumEnUS("The provider is unavailable")
	@EnumZhCN("外部来源暂不可用")
	PROVIDER_UNAVAILABLE,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class MachineAction {
	@EnumEnUS("Place")
	@EnumZhCN("建造")
	PLACE,

	@EnumEnUS("View")
	@EnumZhCN("查看")
	VIEW,

	@EnumEnUS("Run")
	@EnumZhCN("启停")
	RUN,

	@EnumEnUS("Configure")
	@EnumZhCN("配置")
	CONFIGURE,

	@EnumEnUS("Break")
	@EnumZhCN("拆除")
	BREAK,

	@EnumEnUS("Insert")
	@EnumZhCN("存入")
	INSERT,

	@EnumEnUS("Extract")
	@EnumZhCN("取出")
	EXTRACT,

	@EnumEnUS("Transfer ownership")
	@EnumZhCN("转让产权")
	TRANSFER,
}

sealed interface TeamResult<out T> {
	data class Success<T>(val value: T, val revision: Long) : TeamResult<T>

	data class Failure(val code: TeamErrorCode, val detail: String = code.name) : TeamResult<Nothing>
}

data class TeamId(val provider: ResourceLocation, val value: UUID) {
	fun asString(): String = "$provider|$value"

	companion object {
		@JvmField
		val NATIVE_PROVIDER: ResourceLocation = GTPM.id("native")

		@JvmField
		val CODEC: Codec<TeamId> = Codec.STRING.comapFlatMap(::parse, TeamId::asString)

		init {
			FieldCodecs.register(TeamId::class.java, CODEC)
		}

		@JvmStatic
		fun nativeTeam(value: UUID): TeamId = TeamId(NATIVE_PROVIDER, value)

		private fun parse(value: String): DataResult<TeamId> {
			val parts = value.split('|', limit = 2)
			if (parts.size != 2) return DataResult.error { "Invalid team id: $value" }
			val provider = ResourceLocation.tryParse(parts[0])
				?: return DataResult.error { "Invalid team provider: ${parts[0]}" }
			return try {
				DataResult.success(TeamId(provider, UUID.fromString(parts[1])))
			} catch (_: IllegalArgumentException) {
				DataResult.error { "Invalid team UUID: ${parts[1]}" }
			}
		}
	}
}

sealed interface OwnerRef {
	fun asString(): String

	data class Player(val playerId: UUID) : OwnerRef {
		override fun asString(): String = "player|$playerId"
	}

	data class Team(val teamId: TeamId) : OwnerRef {
		override fun asString(): String = "team|${teamId.asString()}"
	}

	data class System(val key: ResourceLocation) : OwnerRef {
		override fun asString(): String = "system|$key"
	}

	companion object {
		@JvmField
		val CODEC: Codec<OwnerRef> = Codec.STRING.comapFlatMap(::parse, OwnerRef::asString)

		init {
			FieldCodecs.register(OwnerRef::class.java, CODEC)
		}

		private fun parse(value: String): DataResult<OwnerRef> {
			val parts = value.split('|', limit = 3)
			return try {
				when (parts.firstOrNull()) {
					"player" -> if (parts.size == 2) {
						DataResult.success(Player(UUID.fromString(parts[1])))
					} else {
						DataResult.error { "Invalid player owner reference: $value" }
					}

					"team" -> if (parts.size == 3) {
						val provider = ResourceLocation.tryParse(parts[1])
							?: return DataResult.error { "Invalid team provider: ${parts[1]}" }
						DataResult.success(Team(TeamId(provider, UUID.fromString(parts[2]))))
					} else {
						DataResult.error { "Invalid team owner reference: $value" }
					}

					"system" -> if (parts.size == 2) {
						val key = ResourceLocation.tryParse(parts[1])
							?: return DataResult.error { "Invalid system owner key: ${parts[1]}" }
						DataResult.success(System(key))
					} else {
						DataResult.error { "Invalid system owner reference: $value" }
					}

					else -> DataResult.error { "Unknown owner reference type: $value" }
				}
			} catch (_: IllegalArgumentException) {
				DataResult.error { "Invalid owner reference: $value" }
			}
		}
	}
}

data class TeamRecord(
	val id: TeamId,
	val name: String,
	val status: TeamStatus,
	val leader: Optional<UUID>,
	val createdAt: Long,
	val revision: Long,
	val partTimeCanUseMachines: Boolean,
	val partTimeCanBreakMachines: Boolean,
	val creator: Optional<UUID> = leader,
	val shortName: String = "",
	val description: String = "",
	val joinPolicy: JoinPolicy = JoinPolicy.INVITE_ONLY,
	val visibility: TeamVisibility = TeamVisibility.DISCOVERABLE,
) {
	companion object {
		@JvmField
		val CODEC: Codec<TeamRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				TeamId.CODEC.fieldOf("id").forGetter(TeamRecord::id),
				Codec.STRING.fieldOf("name").forGetter(TeamRecord::name),
				enumCodec<TeamStatus>()
					.fieldOf("status").forGetter(TeamRecord::status),
				UUIDUtil.CODEC.optionalFieldOf("leader").forGetter(TeamRecord::leader),
				Codec.LONG.fieldOf("created_at").forGetter(TeamRecord::createdAt),
				Codec.LONG.fieldOf("revision").forGetter(TeamRecord::revision),
				Codec.BOOL.optionalFieldOf("part_time_can_use_machines", false)
					.forGetter(TeamRecord::partTimeCanUseMachines),
				Codec.BOOL.optionalFieldOf("part_time_can_break_machines", false)
					.forGetter(TeamRecord::partTimeCanBreakMachines),
				UUIDUtil.CODEC.optionalFieldOf("creator").forGetter(TeamRecord::creator),
				Codec.STRING.optionalFieldOf("short_name", "").forGetter(TeamRecord::shortName),
				Codec.STRING.optionalFieldOf("description", "").forGetter(TeamRecord::description),
				enumCodec<JoinPolicy>().optionalFieldOf("join_policy", JoinPolicy.INVITE_ONLY)
					.forGetter(TeamRecord::joinPolicy),
				enumCodec<TeamVisibility>().optionalFieldOf("visibility", TeamVisibility.DISCOVERABLE)
					.forGetter(TeamRecord::visibility),
			).apply(instance, ::TeamRecord)
		}

		@JvmStatic
		fun create(id: TeamId, name: String, leader: UUID, createdAt: Long): TeamRecord = TeamRecord(
			id = id,
			name = name,
			status = TeamStatus.ACTIVE,
			leader = Optional.of(leader),
			createdAt = createdAt,
			revision = 0,
			partTimeCanUseMachines = false,
			partTimeCanBreakMachines = false,
			creator = Optional.of(leader),
		)
	}
}

data class MembershipRecord(val id: UUID, val playerId: UUID, val teamId: TeamId, val kind: MembershipKind, val status: MembershipStatus, val joinedAt: Long, val endedAt: Long, val source: ResourceLocation = TeamId.NATIVE_PROVIDER, val role: String = "member") {
	companion object {
		@JvmField
		val CODEC: Codec<MembershipRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(MembershipRecord::id),
				UUIDUtil.CODEC.fieldOf("player").forGetter(MembershipRecord::playerId),
				TeamId.CODEC.fieldOf("team").forGetter(MembershipRecord::teamId),
				enumCodec<MembershipKind>()
					.fieldOf("kind").forGetter(MembershipRecord::kind),
				enumCodec<MembershipStatus>().optionalFieldOf("status", MembershipStatus.ACTIVE)
					.forGetter(MembershipRecord::status),
				Codec.LONG.fieldOf("joined_at").forGetter(MembershipRecord::joinedAt),
				Codec.LONG.optionalFieldOf("ended_at", 0L).forGetter(MembershipRecord::endedAt),
				ResourceLocation.CODEC.optionalFieldOf("source", TeamId.NATIVE_PROVIDER)
					.forGetter(MembershipRecord::source),
				Codec.STRING.optionalFieldOf("role", "member").forGetter(MembershipRecord::role),
			).apply(instance, ::MembershipRecord)
		}

		@JvmStatic
		fun active(playerId: UUID, teamId: TeamId, kind: MembershipKind, joinedAt: Long): MembershipRecord = MembershipRecord(
			id = UUID.randomUUID(),
			playerId = playerId,
			teamId = teamId,
			kind = kind,
			status = MembershipStatus.ACTIVE,
			joinedAt = joinedAt,
			endedAt = 0,
		)
	}

	fun end(endedAt: Long): MembershipRecord = copy(status = MembershipStatus.ENDED, endedAt = endedAt)

	fun suspendMembership(): MembershipRecord = copy(status = MembershipStatus.SUSPENDED)

	fun restore(): MembershipRecord = copy(status = MembershipStatus.ACTIVE)
}

data class InvitationRecord(val id: UUID, val teamId: TeamId, val playerId: UUID, val requestedKind: MembershipKind, val inviterId: UUID, val createdAt: Long, val expiresAt: Long, val status: InvitationStatus = InvitationStatus.PENDING) {
	companion object {
		@JvmField
		val CODEC: Codec<InvitationRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(InvitationRecord::id),
				TeamId.CODEC.fieldOf("team").forGetter(InvitationRecord::teamId),
				UUIDUtil.CODEC.fieldOf("player").forGetter(InvitationRecord::playerId),
				enumCodec<MembershipKind>()
					.fieldOf("requested_kind").forGetter(InvitationRecord::requestedKind),
				UUIDUtil.CODEC.fieldOf("inviter").forGetter(InvitationRecord::inviterId),
				Codec.LONG.fieldOf("created_at").forGetter(InvitationRecord::createdAt),
				Codec.LONG.fieldOf("expires_at").forGetter(InvitationRecord::expiresAt),
				enumCodec<InvitationStatus>()
					.optionalFieldOf("status", InvitationStatus.PENDING).forGetter(InvitationRecord::status),
			).apply(instance, ::InvitationRecord)
		}
	}

	fun withStatus(newStatus: InvitationStatus): InvitationRecord = copy(status = newStatus)
}

data class WorkContextRecord(val playerId: UUID, val owner: OwnerRef, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<WorkContextRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("player").forGetter(WorkContextRecord::playerId),
				OwnerRef.CODEC.fieldOf("owner").forGetter(WorkContextRecord::owner),
				Codec.LONG.fieldOf("revision").forGetter(WorkContextRecord::revision),
			).apply(instance, ::WorkContextRecord)
		}

		@JvmStatic
		fun personal(playerId: UUID): WorkContextRecord = WorkContextRecord(playerId, OwnerRef.Player(playerId), 0)
	}
}

@TransPrefix(valuePrefix = TEAM_VALUE)
@VariantEnUS("candidate_pending", "Proposed leader")
@VariantZhCN("candidate_pending", "候选队长")
@VariantEnUS("member", "Member")
@VariantZhCN("member", "成员")
@VariantEnUS("officer", "Officer")
@VariantZhCN("officer", "管理员")
@VariantEnUS("ally", "Ally")
@VariantZhCN("ally", "盟友")
@VariantEnUS("owner", "Owner")
@VariantZhCN("owner", "队长")
@VariantEnUS("invited", "Invited")
@VariantZhCN("invited", "已邀请")
@VariantEnUS("handover", "Transfer leadership")
@VariantZhCN("handover", "移交队长")
data class ExternalBinding(val provider: ResourceLocation, val externalId: String, val teamId: TeamId, val status: ExternalBindingStatus, val revision: Long, val lastSuccess: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<ExternalBinding> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("provider").forGetter(ExternalBinding::provider),
				Codec.STRING.fieldOf("external_id").forGetter(ExternalBinding::externalId),
				TeamId.CODEC.fieldOf("team").forGetter(ExternalBinding::teamId),
				enumCodec<ExternalBindingStatus>()
					.fieldOf("status").forGetter(ExternalBinding::status),
				Codec.LONG.fieldOf("revision").forGetter(ExternalBinding::revision),
				Codec.LONG.optionalFieldOf("last_success", 0L).forGetter(ExternalBinding::lastSuccess),
			).apply(instance, ::ExternalBinding)
		}
	}
}

data class TeamGrant(val id: UUID, val teamId: TeamId, val playerId: UUID, val permission: ResourceLocation, val expiresAt: Long, val active: Boolean, val scope: String = "*") {
	companion object {
		@JvmField
		val CODEC: Codec<TeamGrant> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(TeamGrant::id),
				TeamId.CODEC.fieldOf("team").forGetter(TeamGrant::teamId),
				UUIDUtil.CODEC.fieldOf("player").forGetter(TeamGrant::playerId),
				ResourceLocation.CODEC.fieldOf("permission").forGetter(TeamGrant::permission),
				Codec.LONG.optionalFieldOf("expires_at", 0L).forGetter(TeamGrant::expiresAt),
				Codec.BOOL.optionalFieldOf("active", true).forGetter(TeamGrant::active),
				Codec.STRING.optionalFieldOf("scope", "*").forGetter(TeamGrant::scope),
			).apply(instance, ::TeamGrant)
		}
	}

	fun isEffective(now: Long): Boolean = active && (expiresAt == 0L || expiresAt > now)
}

data class GroupLink(val id: UUID, val parent: TeamId, val child: TeamId, val active: Boolean, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<GroupLink> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(GroupLink::id),
				TeamId.CODEC.fieldOf("parent").forGetter(GroupLink::parent),
				TeamId.CODEC.fieldOf("child").forGetter(GroupLink::child),
				Codec.BOOL.optionalFieldOf("active", true).forGetter(GroupLink::active),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(GroupLink::revision),
			).apply(instance, ::GroupLink)
		}
	}
}

data class AllianceMember(val alliance: ResourceLocation, val teamId: TeamId, val active: Boolean, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<AllianceMember> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("alliance").forGetter(AllianceMember::alliance),
				TeamId.CODEC.fieldOf("team").forGetter(AllianceMember::teamId),
				Codec.BOOL.optionalFieldOf("active", true).forGetter(AllianceMember::active),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(AllianceMember::revision),
			).apply(instance, ::AllianceMember)
		}
	}
}

data class PlayerTeams(val primary: Optional<TeamId>, val partTime: List<TeamId>, val memberships: List<MembershipRecord>, val workContext: WorkContextRecord, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<PlayerTeams> = RecordCodecBuilder.create { instance ->
			instance.group(
				TeamId.CODEC.optionalFieldOf("primary").forGetter(PlayerTeams::primary),
				TeamId.CODEC.listOf().optionalFieldOf("part_time", emptyList())
					.forGetter(PlayerTeams::partTime),
				MembershipRecord.CODEC.listOf().optionalFieldOf("memberships", emptyList())
					.forGetter(PlayerTeams::memberships),
				WorkContextRecord.CODEC.fieldOf("work_context").forGetter(PlayerTeams::workContext),
				Codec.LONG.fieldOf("revision").forGetter(PlayerTeams::revision),
			).apply(instance, ::PlayerTeams)
		}
	}
}

data class RoleDefinition(val key: ResourceLocation, val permissions: List<ResourceLocation>, val delegable: Boolean) {
	companion object {
		@JvmField
		val CODEC: Codec<RoleDefinition> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("key").forGetter(RoleDefinition::key),
				ResourceLocation.CODEC.listOf().optionalFieldOf("permissions", emptyList())
					.forGetter(RoleDefinition::permissions),
				Codec.BOOL.optionalFieldOf("delegable", false).forGetter(RoleDefinition::delegable),
			).apply(instance, ::RoleDefinition)
		}
	}
}

data class RoleBinding(val id: UUID, val teamId: TeamId, val playerId: UUID, val role: ResourceLocation, val scope: String, val expiresAt: Long, val active: Boolean) {
	companion object {
		@JvmField
		val CODEC: Codec<RoleBinding> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(RoleBinding::id),
				TeamId.CODEC.fieldOf("team").forGetter(RoleBinding::teamId),
				UUIDUtil.CODEC.fieldOf("player").forGetter(RoleBinding::playerId),
				ResourceLocation.CODEC.fieldOf("role").forGetter(RoleBinding::role),
				Codec.STRING.optionalFieldOf("scope", "*").forGetter(RoleBinding::scope),
				Codec.LONG.optionalFieldOf("expires_at", 0L).forGetter(RoleBinding::expiresAt),
				Codec.BOOL.optionalFieldOf("active", true).forGetter(RoleBinding::active),
			).apply(instance, ::RoleBinding)
		}
	}

	fun isEffective(now: Long): Boolean = active && (expiresAt == 0L || expiresAt > now)
}

data class DepartmentRecord(val id: UUID, val teamId: TeamId, val name: String, val parentId: Optional<UUID>, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<DepartmentRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(DepartmentRecord::id),
				TeamId.CODEC.fieldOf("team").forGetter(DepartmentRecord::teamId),
				Codec.STRING.fieldOf("name").forGetter(DepartmentRecord::name),
				UUIDUtil.CODEC.optionalFieldOf("parent").forGetter(DepartmentRecord::parentId),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(DepartmentRecord::revision),
			).apply(instance, ::DepartmentRecord)
		}
	}
}

data class PositionRecord(val id: UUID, val teamId: TeamId, val departmentId: Optional<UUID>, val name: String, val permissions: List<ResourceLocation>, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<PositionRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(PositionRecord::id),
				TeamId.CODEC.fieldOf("team").forGetter(PositionRecord::teamId),
				UUIDUtil.CODEC.optionalFieldOf("department").forGetter(PositionRecord::departmentId),
				Codec.STRING.fieldOf("name").forGetter(PositionRecord::name),
				ResourceLocation.CODEC.listOf().optionalFieldOf("permissions", emptyList())
					.forGetter(PositionRecord::permissions),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(PositionRecord::revision),
			).apply(instance, ::PositionRecord)
		}
	}
}

data class AssignmentRecord(val id: UUID, val teamId: TeamId, val playerId: UUID, val positionId: Optional<UUID>, val departmentId: Optional<UUID>, val active: Boolean, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<AssignmentRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(AssignmentRecord::id),
				TeamId.CODEC.fieldOf("team").forGetter(AssignmentRecord::teamId),
				UUIDUtil.CODEC.fieldOf("player").forGetter(AssignmentRecord::playerId),
				UUIDUtil.CODEC.optionalFieldOf("position").forGetter(AssignmentRecord::positionId),
				UUIDUtil.CODEC.optionalFieldOf("department").forGetter(AssignmentRecord::departmentId),
				Codec.BOOL.optionalFieldOf("active", true).forGetter(AssignmentRecord::active),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(AssignmentRecord::revision),
			).apply(instance, ::AssignmentRecord)
		}
	}
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ApprovalStatus {
	@EnumEnUS("Pending")
	@EnumZhCN("待审批")
	PENDING,

	@EnumEnUS("Approved")
	@EnumZhCN("已批准")
	APPROVED,

	@EnumEnUS("Withdrawn")
	@EnumZhCN("已撤回")
	WITHDRAWN,

	@EnumEnUS("Rejected")
	@EnumZhCN("已驳回")
	REJECTED,

	@EnumEnUS("Applied")
	@EnumZhCN("已执行")
	APPLIED,

	@EnumEnUS("Failed")
	@EnumZhCN("执行失败")
	FAILED,

	@EnumEnUS("Expired")
	@EnumZhCN("已过期")
	EXPIRED,
}

data class ApprovalRequestRecord(val id: UUID, val teamId: TeamId, val requesterId: UUID, val requestType: ResourceLocation, val payload: String, val expectedRevision: Long, val status: ApprovalStatus, val reviewerId: Optional<UUID>, val createdAt: Long, val updatedAt: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<ApprovalRequestRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(ApprovalRequestRecord::id),
				TeamId.CODEC.fieldOf("team").forGetter(ApprovalRequestRecord::teamId),
				UUIDUtil.CODEC.fieldOf("requester").forGetter(ApprovalRequestRecord::requesterId),
				ResourceLocation.CODEC.fieldOf("request_type").forGetter(ApprovalRequestRecord::requestType),
				Codec.STRING.optionalFieldOf("payload", "").forGetter(ApprovalRequestRecord::payload),
				Codec.LONG.fieldOf("expected_revision").forGetter(ApprovalRequestRecord::expectedRevision),
				enumCodec<ApprovalStatus>()
					.optionalFieldOf("status", ApprovalStatus.PENDING).forGetter(ApprovalRequestRecord::status),
				UUIDUtil.CODEC.optionalFieldOf("reviewer").forGetter(ApprovalRequestRecord::reviewerId),
				Codec.LONG.fieldOf("created_at").forGetter(ApprovalRequestRecord::createdAt),
				Codec.LONG.fieldOf("updated_at").forGetter(ApprovalRequestRecord::updatedAt),
			).apply(instance, ::ApprovalRequestRecord)
		}
	}

	fun withDecision(newStatus: ApprovalStatus, reviewer: UUID, at: Long): ApprovalRequestRecord = copy(
		status = newStatus,
		reviewerId = Optional.of(reviewer),
		updatedAt = at,
	)
}

@TransPrefix(valuePrefix = TEAM_VALUE)
@VariantEnUS("frozen", "Frozen")
@VariantZhCN("frozen", "冻结")
@VariantEnUS("held", "Held")
@VariantZhCN("held", "保留")
@VariantEnUS("freeze", "Freeze")
@VariantZhCN("freeze", "冻结")
@VariantEnUS("before", "Before")
@VariantZhCN("before", "先处置")
data class AssetSummary(val provider: ResourceLocation, val instanceId: String, val owner: OwnerRef, val displayName: String, val status: String, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<AssetSummary> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("provider").forGetter(AssetSummary::provider),
				Codec.STRING.fieldOf("instance_id").forGetter(AssetSummary::instanceId),
				OwnerRef.CODEC.fieldOf("owner").forGetter(AssetSummary::owner),
				Codec.STRING.optionalFieldOf("display_name", "").forGetter(AssetSummary::displayName),
				Codec.STRING.optionalFieldOf("status", "ACTIVE").forGetter(AssetSummary::status),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(AssetSummary::revision),
			).apply(instance, ::AssetSummary)
		}
	}
}

data class AuditRecord(val id: UUID, val actorId: UUID, val subject: String, val action: ResourceLocation, val result: String, val reason: String, val at: Long, val revision: Long) {
	companion object {
		@JvmField
		val CODEC: Codec<AuditRecord> = RecordCodecBuilder.create { instance ->
			instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(AuditRecord::id),
				UUIDUtil.CODEC.fieldOf("actor").forGetter(AuditRecord::actorId),
				Codec.STRING.fieldOf("subject").forGetter(AuditRecord::subject),
				ResourceLocation.CODEC.fieldOf("action").forGetter(AuditRecord::action),
				Codec.STRING.fieldOf("result").forGetter(AuditRecord::result),
				Codec.STRING.optionalFieldOf("reason", "").forGetter(AuditRecord::reason),
				Codec.LONG.fieldOf("at").forGetter(AuditRecord::at),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(AuditRecord::revision),
			).apply(instance, ::AuditRecord)
		}
	}
}
