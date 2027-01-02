package com.modularmc.gtpm.integration.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.team.ExternalMember
import com.modularmc.gtpm.api.team.ExternalRoster
import com.modularmc.gtpm.api.team.TeamProvider
import com.modularmc.gtpm.api.team.TeamProviderRegistry

import net.minecraft.util.Util
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.util.FakePlayer

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI
import dev.ftb.mods.ftbteams.api.Team
import dev.ftb.mods.ftbteams.api.TeamRank
import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.Locale
import java.util.Optional
import java.util.UUID

object ExternalTeams {
	private lateinit var notifyChange: (Identifier, String) -> Unit

	/**
	 * Call during setup, before starting a server. FTB listeners outlive individual worlds.
	 * Repeated calls replace the notification target without installing duplicate listeners.
	 * The callback must enqueue the IDs for later reconciliation and must not retain a world.
	 */
	@JvmStatic
	fun register(onChange: (Identifier, String) -> Unit) {
		val registered = ::notifyChange.isInitialized
		notifyChange = onChange
		if (registered) return
		if (GTPM.MODS.FTB_TEAMS.isLoaded) FtbParties.register()
	}

	private object FtbParties : TeamProvider {
		override val id: Identifier = GTPM.id(GTValues.MODID_FTB_TEAMS)

		fun register() {
			TeamProviderRegistry.register(this)
			// FTB fires PLAYER_CHANGED before its join/leave events, including for offline removals.
			val bus = NeoForge.EVENT_BUS
			bus.addListener { event: FTBTeamsEvent.TeamCreated -> changed(event.eventData.team()) }
			bus.addListener { event: FTBTeamsEvent.PlayerChangedTeam ->
				event.eventData.previousTeam()?.let(::changed)
				changed(event.eventData.team())
			}
			bus.addListener { event: FTBTeamsEvent.PlayerTransferredOwnership -> changed(event.eventData.team()) }
			bus.addListener { event: FTBTeamsEvent.TeamPropertiesChanged -> changed(event.eventData.team()) }
			bus.addListener { event: FTBTeamsEvent.TeamDeleted -> changed(event.eventData.team()) }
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
