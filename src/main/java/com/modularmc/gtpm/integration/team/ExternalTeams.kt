package com.modularmc.gtpm.integration.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.team.ExternalMember
import com.modularmc.gtpm.api.team.ExternalRoster
import com.modularmc.gtpm.api.team.TeamProvider
import com.modularmc.gtpm.api.team.TeamProviderRegistry

import net.minecraft.Util
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.util.FakePlayer

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI
import dev.ftb.mods.ftbteams.api.Team
import dev.ftb.mods.ftbteams.api.TeamRank
import dev.ftb.mods.ftbteams.api.event.TeamEvent
import earth.terrarium.argonauts.api.events.ArgonautsEvents
import earth.terrarium.argonauts.api.teams.guild.Guild
import earth.terrarium.argonauts.api.teams.guild.GuildApi
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.Locale
import java.util.Optional
import java.util.UUID

object ExternalTeams {
	private lateinit var notifyChange: (ResourceLocation, String) -> Unit

	/**
	 * Call during setup, before starting a server. Both event buses outlive individual worlds.
	 * Repeated calls replace the notification target without installing duplicate listeners.
	 * The callback must enqueue the IDs for later reconciliation and must not retain a world.
	 */
	@JvmStatic
	fun register(onChange: (ResourceLocation, String) -> Unit) {
		val registered = ::notifyChange.isInitialized
		notifyChange = onChange
		if (registered) return
		if (GTPM.MODS.FTB_TEAMS.isLoaded) FtbParties.register()
		if (GTPM.MODS.ARGONAUTS.isLoaded) OdysseyGuilds.register()
	}

	private object FtbParties : TeamProvider {
		override val id: ResourceLocation = GTPM.id(GTValues.MODID_FTB_TEAMS)

		fun register() {
			TeamProviderRegistry.register(this)
			// FTB fires PLAYER_CHANGED before its join/leave events, including for offline removals.
			TeamEvent.CREATED.register { changed(it.team) }
			TeamEvent.PLAYER_CHANGED.register {
				it.previousTeam.ifPresent(::changed)
				changed(it.team)
			}
			TeamEvent.OWNERSHIP_TRANSFERRED.register { changed(it.team) }
			TeamEvent.PROPERTIES_CHANGED.register { changed(it.team) }
			TeamEvent.DELETED.register { changed(it.team) }
		}

		private fun changed(team: Team) {
			if (team.isPartyTeam && !team.isClientTeam) notifyChange(id, team.teamId.toString())
		}

		override fun snapshot(server: MinecraftServer, externalId: String): ExternalRoster? {
			val teamId = externalId.toTeamId() ?: return null
			val api = FTBTeamsAPI.api()
			if (!api.isManagerLoaded) return null
			val manager = api.manager
			if (manager.server !== server) return null
			val team = manager.getTeamByID(teamId).orElse(null) ?: return null
			if (!team.isValid || !team.isPartyTeam || team.teamId != teamId) return null

			val roster = team.members
			val owner = team.owner
			if (owner !in roster || !server.isRealMember(owner)) return null
			val members = ObjectArrayList<ExternalMember>(roster.size)
			for (playerId in roster) {
				val rank = team.getRankForPlayer(playerId)
				if (!rank.isMemberOrBetter || rank.isOwner != (playerId == owner)) return null
				// During load or a team switch the two sides of the same membership can disagree.
				if (manager.getTeamForPlayerID(playerId).orElse(null)?.teamId != teamId) return null
				if (!server.isRealMember(playerId)) continue
				// Officer permissions stay with FTB. Only the verified owner is a leadership candidate.
				members.add(ExternalMember(playerId, rank.name.lowercase(Locale.ROOT), formal = true))
			}
			for (rank in listOf(TeamRank.INVITED, TeamRank.ALLY)) {
				for ((playerId, actual) in team.getPlayersByRank(rank)) {
					if (actual == rank && playerId !in roster && server.isRealMember(playerId)) {
						members.add(ExternalMember(playerId, rank.name.lowercase(Locale.ROOT), formal = false))
					}
				}
			}
			return ExternalRoster(id, teamId.toString(), team.name.string, members, Optional.of(owner), 0L)
		}
	}

	private object OdysseyGuilds : TeamProvider {
		override val id: ResourceLocation = GTPM.id(GTValues.MODID_ARGONAUTS)

		fun register() {
			TeamProviderRegistry.register(this)
			ArgonautsEvents.CreateGuildEvent.register(::changed)
			ArgonautsEvents.ModifyGuildMemberEvent.register { level, guild, _, _ -> changed(level, guild) }
			ArgonautsEvents.RemoveGuildMemberEvent.register { level, guild, _ -> changed(level, guild) }
			ArgonautsEvents.GuildChangedEvent.register(::changed)
			ArgonautsEvents.RemoveGuildEvent.register(::changed)
		}

		private fun changed(level: Level, guild: Guild) {
			if (level is ServerLevel) notifyChange(id, guild.id().toString())
		}

		override fun snapshot(server: MinecraftServer, externalId: String): ExternalRoster? {
			val teamId = externalId.toTeamId() ?: return null
			val level = server.getLevel(Level.OVERWORLD) ?: return null
			val guild = GuildApi.API.get(level, teamId).orElse(null) ?: return null
			if (guild.id() != teamId) return null

			val roster = guild.members()
			val members = ObjectArrayList<ExternalMember>(roster.size)
			var owner: UUID? = null
			for (entry in roster.entries) {
				val status = entry.value.status()
				if (!status.isMember) {
					members.add(ExternalMember(entry.key, status.name.lowercase(Locale.ROOT), formal = false))
					continue
				}
				val playerId = entry.key
				if (!server.isRealMember(playerId)) {
					if (status.isOwner) return null
					continue
				}
				if (status.isOwner) {
					if (owner != null) return null
					owner = playerId
				}
				members.add(ExternalMember(playerId, status.name.lowercase(Locale.ROOT), formal = true))
			}
			// Guild.getOwner() throws for an incomplete guild and accepts the first of multiple owners.
			if (owner == null) return null
			return ExternalRoster(id, teamId.toString(), guild.displayName().string, members, Optional.of(owner), 0L)
		}
	}

	private fun MinecraftServer.isRealMember(playerId: UUID) = playerId != Util.NIL_UUID && playerList.getPlayer(playerId) !is FakePlayer

	private fun String.toTeamId(): UUID? {
		if (length != 36) return null
		val uuid = try {
			UUID.fromString(this)
		} catch (_: IllegalArgumentException) {
			return null
		}
		return uuid.takeIf { it != Util.NIL_UUID && it.toString().equals(this, ignoreCase = true) }
	}
}
