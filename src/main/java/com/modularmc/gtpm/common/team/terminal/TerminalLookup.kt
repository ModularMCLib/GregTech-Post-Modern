package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.UUID

internal enum class Lookup { VIEW, WORK, PLAYER, MEMBER, TEAM, DEPARTMENT, POSITION, PROJECT, ROLE, PROVIDER, OPERATION, ASSET, BANNED, PERMISSION, RECIPIENT }

internal fun MinecraftServer.playerName(id: UUID): String = playerList.getPlayer(id)?.gameProfile?.name ?: profileCache?.get(id)?.orElse(null)?.name ?: id.toString()

internal fun permissionLabel(key: String): Component = when (key) {
	"gtpm:asset/view" -> TerminalTab.label(TerminalTab.ASSETS)
	"gtpm:members/invite" -> actionLabel("invite")
	"gtpm:members/remove" -> actionLabel("remove")
	"gtpm:organization/manage" -> TerminalTab.label(TerminalTab.TREE)
	"gtpm:audit/view" -> TerminalTab.label(TerminalTab.AUDIT)
	"gtpm:approval/review" -> TerminalTab.label(TerminalTab.APPROVAL)
	"gtpm:research/read" -> TerminalTab.label(TerminalTab.RESEARCH)
	else -> if (key.startsWith("gtpm:machine/")) valueLabel(key.substringAfter('/')) else ResourceLocation.tryParse(key)?.let(TeamExtensions.permissions::get) ?: Component.literal(key)
}

/** Pickers share the page's visibility rules. A result is a display choice, never an authorization. */
internal fun TeamDirectory.suggest(player: ServerPlayer, team: TeamRecord?, source: Lookup, query: String, start: Int, request: Long): Suggestions {
	val actor = player.uuid
	val server = player.server
	val entries = ObjectArrayList<Option>()
	fun suggest(key: Any, label: Component, enabled: Boolean = true) {
		val name = key.toString()
		if (query.isEmpty() || name.contains(query, true) || label.string.contains(query, true)) entries.add(Option(name, label, enabled))
	}
	fun option(key: Any, name: String) = suggest(key, Component.literal(name))
	val id = team?.id
	val leader = team != null && team.leader.orElse(null) == actor
	when (source) {
		Lookup.WORK -> {
			suggest("personal", TerminalText.PERSONAL())
			for ((val teamId, val kind) in memberships(actor).sortedBy { it.kind }) {
				val owner = data.teams.getValue(teamId)
				val allowed = can(actor, owner, "machine/place")
				val label = TeamText.ITEM(owner.name, valueLabel(kind))
				suggest(teamId.value, if (allowed) label else TerminalText.NO_BUILD(label), allowed)
			}
		}

		Lookup.VIEW, Lookup.TEAM, Lookup.RECIPIENT -> for (row in data.teams.values) {
			if (source != Lookup.VIEW && (row.id == id || row.status != TeamStatus.ACTIVE)) continue
			if (!visible(actor, row)) continue
			val kind = roster.active(actor, row.id)?.kind
			val label = TeamText.ITEM(row.name, valueLabel(kind ?: row.status))
			if (source == Lookup.RECIPIENT) suggest("team:${row.id.value}", RecordLabel.ORGANIZATION(label)) else suggest(row.id.value, label)
		}

		Lookup.PLAYER -> for (other in server.playerList.players) {
			if (other.isInvisibleTo(player) || other == player) continue
			option(other.uuid, other.gameProfile.name)
		}

		Lookup.MEMBER -> if (id != null && roster.active(actor, id) != null) {
			for ((val playerId, val status) in roster.rows(id)) if (status == MembershipStatus.ACTIVE) option(playerId, server.playerName(playerId))
		}

		Lookup.DEPARTMENT, Lookup.POSITION, Lookup.PROJECT -> if (id != null && roster.active(actor, id) != null) {
			when (source) {
				Lookup.DEPARTMENT -> for ((val departmentId = id, val teamId, val name) in data.departments.values) if (teamId == id) option(departmentId, name)
				Lookup.POSITION -> for ((val positionId = id, val teamId, val name) in data.positions.values) if (teamId == id) option(positionId, name)
				else -> for ([project, owner] in data.projects) if (owner == id) option(project, data.projectNames.getValue(project))
			}
		}

		Lookup.ROLE -> if (leader) {
			data.roles.keys.filter { it.path.startsWith("role/${team.id.value}/") }.forEach {
				val role = it.path.removePrefix("role/${team.id.value}/")
				option(role, role)
			}
		}

		Lookup.PERMISSION -> if (leader) {
			for (action in MachineAction.entries) suggest("gtpm:machine/${action.name.lowercase()}", TeamText.ITEM(TerminalTab.label(TerminalTab.ASSETS), valueLabel(action)))
			for (path in listOf("asset/view", "members/invite", "members/remove", "organization/manage", "audit/view", "approval/review", "research/read")) {
				val key = "gtpm:$path"
				suggest(key, permissionLabel(key))
			}
			for ([key, label] in TeamExtensions.permissions) suggest(key, label)
		}

		Lookup.PROVIDER -> if (leader) TeamProviderRegistry.ids().forEach { option(it, it.toString()) }

		Lookup.OPERATION -> if (leader) {
			for ([key, op] in TeamExtensions.operations) {
				if (permitted(actor, team, op.permission)) option(key, key.toString())
			}
		}

		Lookup.ASSET -> if (team != null && (can(actor, team, "asset/view") || data.archiveViewer(team, actor))) {
			for ([key, asset] in data.assets) {
				(val owner, val instanceId, val displayName) = asset
				if (owner == OwnerRef.Team(team.id)) suggest(instanceId, TeamText.ITEM(data.number("EQ", key), Component.translatable(displayName)))
			}
		}

		Lookup.BANNED -> if (leader) {
			val prefix = "${team.id.asString()}|"
			data.bans.filter { it.startsWith(prefix) }.forEach { key ->
				key.removePrefix(prefix).uuidOrNull()?.let { option(it, server.playerName(it)) }
			}
		}
	}
	if (source == Lookup.RECIPIENT) {
		for (other in server.playerList.players) {
			if (!other.isInvisibleTo(player)) suggest("player:${other.uuid}", TeamText.ITEM(FormLabel.PLAYER(), other.gameProfile.name))
		}
	}
	if (source != Lookup.WORK) entries.sortWith(compareBy({ it.label.string }, { it.key }))
	val offset = start.coerceIn(0, ((entries.size - 1) / Suggestions.SIZE) * Suggestions.SIZE)
	return Suggestions(request, source.name, query, offset, entries.size, ObjectArrayList(entries.subList(offset, minOf(offset + Suggestions.SIZE, entries.size))))
}
