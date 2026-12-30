package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import java.util.UUID

internal fun TeamDirectory.relationships(actor: UUID, team: TeamRecord): Page = with(data) {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val rows = buildList {
		for ((val child, val parent, val active) in groupLinks.values) {
			if (child != id && parent != id) continue
			if (!active && !leader) continue
			val other = if (child == id) parent else child
			if (other in isolated) continue
			val related = teams[other] ?: continue
			val canSee = visible(actor, related)
			val row = Row(
				if (leader || canSee) other.value.toString() else "",
				if (canSee) Component.literal(related.name) else FormLabel.TEAM(),
				team = other.takeIf { canSee },
				code = if (canSee) number("ORG", other.asString()) else "",
				subtitle = if (child == id) RecordLabel.PARENT() else RecordLabel.CHILD(),
				state = if (active) RecordLabel.EFFECTIVE() else RecordLabel.APPLICATION(),
			)
			if (leader) {
				row.actions.add("detach")
				if (!active && parent == id) row.actions.add("attach")
			}
			add(row)
		}
		for ((val alliance, val teamId, val active) in allianceMembers.values) {
			if (teamId != id && alliances[alliance] != id) continue
			if (!active && !leader && teamId != id) continue
			if (teamId in isolated) continue
			val owner = teams[teamId] ?: continue
			val canSee = teamId == id || visible(actor, owner)
			val row = Row(
				alliance.toString(),
				if (canSee) Component.literal(owner.name) else FormLabel.TEAM(),
				team = teamId.takeIf { canSee },
				code = number("ALN", alliance),
				subtitle = Component.literal(alliance.toString()),
				state = if (active) RecordLabel.EFFECTIVE() else RecordLabel.APPLICATION(),
			)
			if (teamId == id && leader) {
				row.actions.add("exit")
				if (active) row.actions.add("share")
				val prefix = "$alliance|${teamId.asString()}|"
				shares.asSequence().filter { it.startsWith(prefix) }.take(32).forEach { share ->
					row.details.add(Component.literal(share.removePrefix(prefix).replace('|', ' ')))
				}
			}
			if (teamId != id && !active && leader) row.actions.add("admit")
			add(row)
		}
		val prefix = "${id.asString()}|"
		for ([key, rule] in rules) {
			if (key.startsWith(prefix)) {
				val permission = key.removePrefix(prefix)
				add(Row(permission, Component.literal(permission), subtitle = FormLabel.RULE(), state = rule.label()))
			}
		}
	}
	Page(rows, if (leader) listOf("parent", "rule", "alliance", "sign") else emptyList())
}

internal fun TeamDirectory.external(actor: UUID, team: TeamRecord, server: MinecraftServer): Page = with(data) {
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val link = bindings.current(id) ?: return if (leader && TeamProviderRegistry.ids().isNotEmpty()) {
		Page(emptyList(), listOf("bind"))
	} else {
		Page(if (TeamProviderRegistry.ids().isEmpty()) listOf(Row(id.value.toString(), RecordLabel.NO_PROVIDER())) else emptyList(), emptyList())
	}
	val facts = externalFacts[link.key].orEmpty()
	val rows = buildList {
		val summary = Row(
			link.key,
			Component.literal(externalNames[link.key] ?: link.externalId),
			subtitle = Component.literal(link.provider.toString()),
			state = valueLabel(link.status),
		)
		if (link.key !in verified) summary.details.add(RecordLabel.PAUSED())
		if (link.lastSuccess != 0L) summary.details.add(RecordLabel.LAST_SYNC(timeLabel(link.lastSuccess)))
		team.leader.orElse(null)?.let { summary.details.add(RecordLabel.LEADER(server.playerName(it))) }
		add(summary)
		if (!leader) return@buildList
		val candidate = bindings.candidate(link)
		externalLeaders[link.key]?.let {
			summary.details.add(RecordLabel.EXTERNAL_LEADER(server.playerName(it)))
			if (roster.active(it, id)?.kind != MembershipKind.PRIMARY) summary.details.add(RecordLabel.STALE_ROLE())
		}
		for ([uuid, rank] in facts.entries.sortedBy { it.key != candidate }) {
			val row = Row(
				uuid.toString(),
				Component.literal(server.playerName(uuid)),
				subtitle = valueLabel(rank.substringAfter('/')),
				state = if (uuid == candidate) valueLabel("candidate_pending") else roster.active(uuid, id)?.kind?.let(::valueLabel) ?: RecordLabel.UNASSIGNED(),
			)
			if (uuid == candidate) row.actions.add("candidate")
			if (team.memberKey(uuid) in exclusions) row.details.add(actionLabel("refuse"))
			add(row)
		}
	}
	val actions = buildList {
		if (leader) {
			add(if (link.status == ExternalBindingStatus.PAUSED || link.key !in verified) "resume" else "pause")
			addAll(listOf("binding", "unbind"))
		} else if (team.memberKey(actor) in exclusions) {
			add("allow")
		} else if (actor in facts) {
			add("refuse")
		}
	}
	Page(rows, actions)
}
