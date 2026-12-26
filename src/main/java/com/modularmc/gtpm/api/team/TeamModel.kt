package com.modularmc.gtpm.api.team

import com.modularmc.gtpm.GTPM

import net.minecraft.core.UUIDUtil
import net.minecraft.resources.ResourceLocation

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.Optional
import java.util.UUID

enum class TeamStatus {
    ACTIVE,
    ARCHIVED,
}

enum class MembershipKind {
    PRIMARY,
    PART_TIME,
}

enum class MembershipStatus {
    ACTIVE,
    ENDED,
}

data class TeamId(val provider: ResourceLocation, val value: UUID) {
    fun asString(): String = "$provider|$value"

    companion object {
        @JvmField
        val NATIVE_PROVIDER: ResourceLocation = GTPM.id("native")

        @JvmField
        val CODEC: Codec<TeamId> = Codec.STRING.comapFlatMap(::parse, TeamId::asString)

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
) {
    companion object {
        @JvmField
        val CODEC: Codec<TeamRecord> = RecordCodecBuilder.create { instance ->
            instance.group(
                TeamId.CODEC.fieldOf("id").forGetter(TeamRecord::id),
                Codec.STRING.fieldOf("name").forGetter(TeamRecord::name),
                Codec.STRING.xmap(TeamStatus::valueOf, TeamStatus::name)
                    .fieldOf("status").forGetter(TeamRecord::status),
                UUIDUtil.CODEC.optionalFieldOf("leader").forGetter(TeamRecord::leader),
                Codec.LONG.fieldOf("created_at").forGetter(TeamRecord::createdAt),
                Codec.LONG.fieldOf("revision").forGetter(TeamRecord::revision),
                Codec.BOOL.optionalFieldOf("part_time_can_use_machines", false)
                    .forGetter(TeamRecord::partTimeCanUseMachines),
                Codec.BOOL.optionalFieldOf("part_time_can_break_machines", false)
                    .forGetter(TeamRecord::partTimeCanBreakMachines),
            ).apply(instance, ::TeamRecord)
        }

        @JvmStatic
        fun create(id: TeamId, name: String, leader: UUID, createdAt: Long): TeamRecord =
            TeamRecord(id, name, TeamStatus.ACTIVE, Optional.of(leader), createdAt, 0, false, false)
    }

    fun withRevision(newRevision: Long): TeamRecord = copy(revision = newRevision)

    fun withStatus(newStatus: TeamStatus, newRevision: Long): TeamRecord =
        copy(status = newStatus, revision = newRevision)

    fun withPolicy(canUse: Boolean, canBreak: Boolean, newRevision: Long): TeamRecord =
        copy(
            partTimeCanUseMachines = canUse,
            partTimeCanBreakMachines = canBreak,
            revision = newRevision,
        )
}

data class MembershipRecord(
    val id: UUID,
    val playerId: UUID,
    val teamId: TeamId,
    val kind: MembershipKind,
    val status: MembershipStatus,
    val joinedAt: Long,
    val endedAt: Long,
) {
    companion object {
        @JvmField
        val CODEC: Codec<MembershipRecord> = RecordCodecBuilder.create { instance ->
            instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(MembershipRecord::id),
                UUIDUtil.CODEC.fieldOf("player").forGetter(MembershipRecord::playerId),
                TeamId.CODEC.fieldOf("team").forGetter(MembershipRecord::teamId),
                Codec.STRING.xmap(MembershipKind::valueOf, MembershipKind::name)
                    .fieldOf("kind").forGetter(MembershipRecord::kind),
                Codec.STRING.xmap(MembershipStatus::valueOf, MembershipStatus::name)
                    .fieldOf("status").forGetter(MembershipRecord::status),
                Codec.LONG.fieldOf("joined_at").forGetter(MembershipRecord::joinedAt),
                Codec.LONG.optionalFieldOf("ended_at", 0L).forGetter(MembershipRecord::endedAt),
            ).apply(instance, ::MembershipRecord)
        }

        @JvmStatic
        fun active(playerId: UUID, teamId: TeamId, kind: MembershipKind, joinedAt: Long): MembershipRecord =
            MembershipRecord(UUID.randomUUID(), playerId, teamId, kind, MembershipStatus.ACTIVE, joinedAt, 0)
    }

    fun end(endedAt: Long): MembershipRecord =
        copy(status = MembershipStatus.ENDED, endedAt = endedAt)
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
