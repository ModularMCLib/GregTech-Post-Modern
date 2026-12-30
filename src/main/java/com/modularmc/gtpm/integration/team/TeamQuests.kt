package com.modularmc.gtpm.integration.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.team.OwnerRef
import com.modularmc.gtpm.api.team.TeamExtensions
import com.modularmc.gtpm.api.team.TeamStatus
import com.modularmc.gtpm.common.team.TeamDirectory
import com.modularmc.gtpm.common.team.key
import com.modularmc.gtpm.common.team.permitted
import com.modularmc.gtpm.common.team.uuidOrNull

import net.minecraft.server.level.ServerLevel

import dev.ftb.mods.ftbquests.api.FTBQuestsAPI
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI
import earth.terrarium.heracles.common.handlers.progress.QuestProgressHandler
import earth.terrarium.heracles.common.handlers.quests.QuestHandler

import java.util.UUID

/** Null is unavailable. RecipeCondition.check must never invert unavailable progress into success. */
object TeamQuests {
	@JvmStatic
	fun ftb(machine: MetaMachine, questId: Long): Boolean? = FtbSupport.completed(machine, questId)

	@JvmStatic
	fun heracles(machine: MetaMachine, questId: String): Boolean? = HeraclesSupport.completed(machine, questId)

	private object FtbSupport {
		fun completed(machine: MetaMachine, questId: Long): Boolean? {
			val server = (machine.level as? ServerLevel)?.server ?: return null
			val api = FTBTeamsAPI.api()
			if (!api.isManagerLoaded || api.manager.server !== server) return null
			val file = FTBQuestsAPI.api().getQuestFile(false) ?: return null
			val quest = file.get(questId) ?: return null
			val directory = TeamDirectory.get(server)
			val owner = machine.ownerRef
			if (owner is OwnerRef.Team) {
				if (owner.teamId in directory.isolated) return null
				val binding = directory.bindings.current(owner.teamId)
				if (binding != null && binding.provider == GTPM.id(GTValues.MODID_FTB_TEAMS)) {
					if (binding.key !in directory.data.verified) return null
					val id = binding.externalId.uuidOrNull() ?: return null
					val party = api.manager.getTeamByID(id).orElse(null) ?: return null
					if (!party.isValid || !party.isPartyTeam) return null
					return file.getNullableTeamData(id)?.isCompleted(quest) ?: false
				}
			}
			return directory.progress(owner, "ftb/$questId") { player ->
				val current = api.manager.getTeamForPlayerID(player).orElse(null)
				if (current == null || !current.isValid) null else file.getNullableTeamData(current.teamId)?.isCompleted(quest) ?: false
			}
		}
	}

	private object HeraclesSupport {
		fun completed(machine: MetaMachine, questId: String): Boolean? {
			val server = (machine.level as? ServerLevel)?.server ?: return null
			val quest = QuestHandler.get(questId) ?: return null
			return TeamDirectory.get(server).progress(machine.ownerRef, "heracles/$questId") { player ->
				val handler = QuestProgressHandler.getProgress(server, player) ?: return@progress null
				val progress = handler.getProgress(questId)
				if (progress == null) quest.tasks().isEmpty() else progress.isComplete || quest.tasks().isEmpty()
			}
		}
	}

	private inline fun TeamDirectory.progress(owner: OwnerRef?, scope: String, query: (UUID) -> Boolean?): Boolean? {
		if (owner is OwnerRef.Player) return query(owner.playerId)
		if (owner !is OwnerRef.Team) return null
		if (owner.teamId in isolated) return null
		val team = data.teams[owner.teamId]?.takeIf { it.status == TeamStatus.ACTIVE } ?: return null
		var found = false
		var missing = false
		for (player in teamMembers(team.id)) {
			if (!permitted(player, team, TeamExtensions.questContribution, scope)) continue
			when (query(player)) {
				true -> return true
				false -> found = true
				null -> missing = true
			}
		}
		return if (found && !missing) false else null
	}
}
