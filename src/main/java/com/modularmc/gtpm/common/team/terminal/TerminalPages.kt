package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*
import com.modularmc.gtpm.common.team.TeamText.value

import net.minecraft.network.chat.Component

import java.util.UUID

internal val pages = TeamText.pages.keys

internal data class Row(val key: String, val label: Component, val team: TeamId? = null, val offer: TeamId? = null, val revision: Long = 0L)
internal data class Page(val rows: List<Row>, val actions: List<String>)

/** Only visible rows leave the server. Selecting a directory entry never selects a work identity. */
internal fun TeamDirectory.page(actor: UUID, team: TeamRecord?, tab: String): Page? = with(data) {
	if (tab == "teams" || (team == null && tab == "overview")) {
		val rows = teams.values.filter { visible(actor, it) }.sortedBy { it.name }.map {
			Row(it.id.value.toString(), TeamText.detail(number("ORG", it.id.asString()), it.name, value(roster.active(actor, it.id)?.kind ?: it.status)), it.id)
		}
		val offered = offers.mapNotNull { [key, receiver] ->
			val asset = assets[key] ?: return@mapNotNull null
			val from = (asset.owner as? OwnerRef.Team)?.teamId ?: return@mapNotNull null
			val source = teams[from]?.takeUnless { from in isolated } ?: return@mapNotNull null
			val accepts = when (receiver) {
				is OwnerRef.Player -> receiver.playerId == actor
				is OwnerRef.Team -> receiver.teamId !in isolated && teams[receiver.teamId]?.let { (val status, val leader) -> status == TeamStatus.ACTIVE && leader.orElse(null) == actor } == true
				else -> false
			}
			if (!accepts) return@mapNotNull null
			Row(asset.instanceId, TeamText.item(value("acceptasset"), Component.translatable(asset.displayName)), offer = from, revision = source.revision)
		}
		val buttons = if (offered.isEmpty()) listOf("create", "personal") else listOf("acceptasset", "create", "personal")
		return Page(offered + rows, buttons)
	}
	if (team == null) return null
	val id = team.id
	val leader = team.leader.orElse(null) == actor
	val member = roster.active(actor, id)
	val archived = team.status == TeamStatus.ARCHIVED
	val manager = can(actor, team, "organization/manage")
	val reviewer = canReview(actor, team)
	val viewAssets = can(actor, team, "asset/view") || archiveViewer(team, actor)
	val actions = mutableListOf<String>()
	val rows = buildList {
		fun row(key: Any, label: Component) {
			add(Row(key.toString(), label))
		}
		fun row(key: Any, label: String) = row(key, Component.literal(label.take(256)))
		when (tab) {
			"overview" -> {
				row(id.value, TeamText.status(team.name, value(team.status), team.revision))
				row(id.value, "${team.shortName}  ${team.description}")
				row(id.value, TeamText.item(value(team.joinPolicy), value(team.visibility)))
				if (member != null) {
					row(actor, value(member.kind))
					if (can(actor, team, "machine/place")) actions.add("represent")
					actions.add("personal")
					if (!leader) actions.add("leave")
				} else if (!archived && team.joinPolicy in listOf(JoinPolicy.OPEN, JoinPolicy.APPROVAL)) {
					actions.addAll(listOf("primary", "join"))
				}
				if (leader && !archived) actions.addAll(listOf("profile", "admission"))
			}

			"people" -> {
				if (member != null) {
					roster.rows(id).forEach {
						row(it.playerId, TeamText.detail(number("MEM", it.id), value(it.kind), TeamText.item(value(it.status), it.playerId.toString())))
					}
				}
				val invite = can(actor, team, "members/invite")
				invitations.values.filter { (val teamId, val playerId, val status, val expiresAt) ->
					teamId == id && (playerId == actor || invite) && status == InvitationStatus.PENDING && expiresAt > now()
				}.forEach {
					row(it.id, TeamText.invitation((if (it.inviterId == it.playerId) TeamText.application else TeamText.invited)(), value(it.requestedKind), it.playerId.toString()))
				}
				actions.addAll(listOf("accept", "decline"))
				if (invite) actions.add("invite")
				if (leader) actions.addAll(listOf("transfer", "remove", "ban", "unban"))
			}

			"tree" -> {
				if (member == null) return null
				fun children(parent: UUID?, depth: Int) {
					for (dept in departments.values.filter { (val teamId, val parentId) -> teamId == id && parentId.orElse(null) == parent }) {
						row(dept.id, "  ".repeat(depth.coerceAtMost(10)) + "└ " + number("DEP", dept.id) + " " + dept.name)
						children(dept.id, depth + 1)
					}
				}
				children(null, 0)
				positions.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.position("${number("POS", it.id)} ${it.name}")) }
				assignments.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.assignment(it.playerId.toString(), it.positionId.orElse(null)?.toString().orEmpty())) }
				projects.filterValues { it == id }.keys.forEach { row(it, TeamText.project(projectNames[it].orEmpty())) }
				if (manager) actions.addAll(organizationActions - "organization")
			}

			"roles" -> {
				if (member == null) return null
				MachineAction.entries.forEach { row(it, TeamText.access(value(it), (if (canPerformMachineAction(actor, OwnerRef.Team(id), it)) TeamText.allow else TeamText.deny)())) }
				if (leader) {
					roles.values.filter { it.key.path.startsWith("role/${id.value}/") }.forEach { row(it.key, TeamText.record(it)) }
					roleBindings.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.record(it)) }
					grants.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.item(number("GR", it.id), TeamText.record(it))) }
					actions.addAll(accessActions - "grants")
				}
			}

			"assets", "archive" -> {
				if (!viewAssets) return null
				assets.values.filter { it.owner == OwnerRef.Team(id) }.forEach {
					val state = (if (it.key in loaded) TeamText.online else TeamText.offline)()
					val description = Component.translatable(it.displayName)
						.append(" " + categories[it.key].orEmpty())
						.append(" ").append(assetPlans[it.key]?.let(TeamText::value) ?: Component.empty())
						.append(" " + locations[it.key].orEmpty())
					row(it.instanceId, TeamText.asset(TeamText.item(number("EQ", it.key), value(it.status)), state, description))
				}
				for ([key, provider] in TeamExtensions.assets) {
					if (!permitted(actor, team, provider.permission)) continue
					try {
						provider.list(id, actor).filter { it.owner == OwnerRef.Team(id) && it.provider == key }.forEach {
							row(it.instanceId, TeamText.asset(key.toString(), it.status, it.displayName))
						}
					} catch (error: RuntimeException) {
						GTPM.LOGGER.error("Asset provider {} failed for team {}", key, id, error)
					}
				}
				actions.add("dispose")
				if (leader && !archived) actions.addAll(if (tab == "archive") listOf("plan", "archive") else listOf("classify", "port", "offer"))
				if (archived) actions.add("offer")
				if (leader && archived) actions.add("recover")
				if (archived) {
					archiveJobs.filterValues { it == id }.keys.forEach { job ->
						row(job, TeamText.detail(jobProviders.getValue(job).toString(), value(jobPolicies.getValue(job)), jobResults[job].orEmpty()))
					}
				}
			}

			"approval" -> {
				if (member == null && !archived) return null
				approvals.values.filter { (val teamId, val requesterId) -> teamId == id && (reviewer || requesterId == actor) }.forEach {
					row(it.id, TeamText.detail(TeamText.item(number("REQ", it.id), it.requestType.toString()), value(it.status), TeamText.item(execution[it.id]?.let(TeamText::value) ?: Component.empty(), it.payload)))
				}
				if (reviewer) actions.addAll(listOf("approve", "reject"))
				if (leader && !archived) actions.addAll(listOf("reviewer", "quorum"))
				if (approvals.values.any { (val teamId, val requesterId, val status) -> teamId == id && requesterId == actor && status == ApprovalStatus.PENDING }) actions.add("cancel")
			}

			"relations" -> {
				if (member == null) return null
				groupLinks.values.filter { (val child, val parent) -> child == id || parent == id }.forEach {
					val other = if (it.child == id) it.parent else it.child
					row(other.value, TeamText.item((if (it.active) TeamText.group else TeamText.application)(), teams[other]?.name.orEmpty()))
				}
				allianceMembers.values.filter { (val teamId, val alliance) -> teamId == id || alliances[alliance] == id }.forEach { row(it.alliance, TeamText.detail(TeamText.item(number("ALN", it.alliance), it.alliance.toString()), it.teamId.value.toString(), value(if (it.active) "active" else "pending"))) }
				if (leader) actions.addAll(relationActions - "relations")
			}

			"external" -> {
				if (member == null) return null
				bindings.current(id)?.let { link ->
					row(link.key, TeamText.detail(link.provider.toString(), value(link.status), externalNames[link.key].orEmpty()))
					if (leader) bindings.candidate(link)?.let { row(it, TeamText.item(value("candidate_pending"), it.toString())) }
					if (leader) externalFacts[link.key]?.forEach { [uuid, rank] -> row(uuid, TeamText.item(value(rank.substringAfter('/')), uuid.toString())) }
				}
				if (leader) actions.addAll(bindingActions - "refuse") else actions.addAll(listOf("refuse", "allow"))
			}

			"audit" -> {
				if (!can(actor, team, "audit/view") && !(archived && leader)) return null
				audits.asReversed().filter { it.subject == id.asString() }.forEach { row(it.id, TeamText.item(number("AUD", it.id), TeamText.record(it))) }
			}

			"research" -> {
				if (member == null) return null
				benefits.filterKeys { it.startsWith("${id.asString()}|") }.forEach { [key, value] -> row(key, TeamText.item(key.substringAfterLast('|'), (if (value) TeamText.allow else TeamText.deny)())) }
				val policy = researchPolicy[id] ?: ResearchSharing.MEMBERS
				row(id.value, TeamText.item(TeamText.pages.getValue("research")(), TeamText.value(policy)))
				for ([key, page] in TeamExtensions.pages) {
					if (!permitted(actor, team, page.permission)) continue
					try {
						page.rows(id, actor).forEach { row(key, it) }
					} catch (error: RuntimeException) {
						GTPM.LOGGER.error("Team page {} failed for {}", key, id, error)
					}
				}
				if (leader) actions.addAll(listOf("benefit", "research", "business"))
			}

			else -> return null
		}
	}
	Page(rows, actions)
}
