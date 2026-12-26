package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.team.MembershipRecord
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.WorkContextRecord
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData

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
            ).apply(instance, ::TeamPersistentState)
        }

        @JvmStatic
        fun empty(): TeamPersistentState = TeamPersistentState(emptyList(), emptyList(), emptyList())
    }
}

class TeamSavedData private constructor() : ManagedSavedData() {
    @SaveField(nbtKey = "team_state")
    private var state: TeamPersistentState = TeamPersistentState.empty()

    init {
        setDirty()
    }

    private constructor(tag: CompoundTag, registries: HolderLookup.Provider) : this() {
        loadFields(tag, registries)
        setDirty(false)
    }

    fun state(): TeamPersistentState = state

    fun replaceState(value: TeamPersistentState) {
        if (state == value) return
        state = value
        setDirty()
    }

    companion object {
        private const val DATA_NAME = "gtpm_team_data"

        init {
            FieldCodecs.register(TeamPersistentState::class.java, TeamPersistentState.CODEC)
        }

        @JvmStatic
        fun getOrCreate(level: ServerLevel): TeamSavedData =
            level.dataStorage.computeIfAbsent(
                SavedData.Factory(
                    { TeamSavedData() },
                    { tag, provider -> TeamSavedData(tag, provider) },
                ),
                DATA_NAME,
            )
    }
}
