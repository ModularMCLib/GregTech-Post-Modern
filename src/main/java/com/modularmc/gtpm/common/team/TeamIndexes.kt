package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

/** Invalid rows stay on disk for repair. Never pick a winner based on map traversal order. */
internal fun TeamSavedData.quarantine(): Set<TeamId> {
	val invalid = ObjectOpenHashSet<TeamId>()
	val primary = Object2ObjectOpenHashMap<UUID, TeamId>()
	val membership = ObjectOpenHashSet<Pair<TeamId, UUID>>()
	val leaders = ObjectOpenHashSet<TeamId>()
	for ([key, row] in memberships) {
		if (row.status == MembershipStatus.ENDED) continue
		val team = teams[row.teamId]
		if (key != row.id || team == null || !membership.add(row.teamId to row.playerId)) invalid.add(row.teamId)
		if (row.kind == MembershipKind.PRIMARY) {
			val old = primary.putIfAbsent(row.playerId, row.teamId)
			if (old != null) {
				invalid.add(old)
				invalid.add(row.teamId)
			}
			if (team?.leader?.orElse(null) == row.playerId && row.status == MembershipStatus.ACTIVE &&
				row.source == TeamId.NATIVE_PROVIDER
			) {
				leaders.add(row.teamId)
			}
		}
	}
	for ([key, team] in teams) {
		if (team.id != key || (team.status == TeamStatus.ACTIVE && key !in leaders)) invalid.add(key)
	}
	val bound = ObjectOpenHashSet<TeamId>()
	for ([key, link] in externalBindings) {
		if (link.status != ExternalBindingStatus.UNBOUND && (key != link.key || !bound.add(link.teamId) || link.teamId !in teams)) invalid.add(link.teamId)
	}
	val parents = Object2ObjectOpenHashMap<TeamId, TeamId>()
	for (link in groupLinks.values) {
		if (!link.active) continue
		if (link.parent !in teams || link.child !in teams || parents.putIfAbsent(link.child, link.parent) != null) invalid.add(link.child)
	}
	for (child in parents.keys) {
		val path = ObjectOpenHashSet<TeamId>()
		var current: TeamId? = child
		while (current != null) {
			if (current in invalid || !path.add(current)) {
				invalid.addAll(path)
				break
			}
			current = parents[current]
		}
	}
	if (invalid.isNotEmpty()) GTPM.LOGGER.error("Isolated inconsistent team records in gtpm_team_data: {}", invalid)
	return invalid
}

/** Keep identities and display numbers independent. Counters and allocations survive retirement and reload. */
internal fun TeamSavedData.number(kind: String, key: Any): String = codes.getOrPut("$kind|$key") {
	val sequence = (counters[kind] ?: 0L) + 1
	counters[kind] = sequence
	"$kind-${sequence.toString().padStart(6, '0')}"
}

internal fun TeamSavedData.indexNumbers() {
	for (id in teams.keys) number("ORG", id.asString())
	for (row in memberships.values) number("MEM", row.id)
	for (id in departments.keys) number("DEP", id)
	for (id in positions.keys) number("POS", id)
	for (id in alliances.keys) number("ALN", id)
	for (id in grants.keys) number("GR", id)
	for (id in approvals.keys) number("REQ", id)
	for (key in assets.keys) number("EQ", key)
	for (row in audits) number("AUD", row.id)
}
