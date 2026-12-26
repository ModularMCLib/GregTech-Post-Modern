package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component

import java.util.UUID

internal data class Row(val key: String, val label: Component, val team: TeamId? = null, val offer: TeamId? = null, val revision: Long = 0L)
internal data class Page(val rows: List<Row>, val actions: List<String>)

/** Only visible rows leave the server. Selecting a directory entry never selects a work identity. */
internal fun TeamDirectory.page(actor: UUID, team: TeamRecord?, tab: String): Page? = with(data) {
	if (tab == TerminalTab.TEAMS || (team == null && tab == TerminalTab.OVERVIEW)) {
		val rows = teams.values.filter { visible(actor, it) }.sortedBy { it.name }.map {
			Row(it.id.value.toString(), TeamText.DETAIL(number("ORG", it.id.asString()), it.name, valueLabel(roster.active(actor, it.id)?.kind ?: it.status)), it.id)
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
			Row(asset.instanceId, TeamText.ITEM(actionLabel("acceptasset"), Component.translatable(asset.displayName)), offer = from, revision = source.revision)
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
			TerminalTab.OVERVIEW -> {
				row(id.value, TeamText.STATUS(team.name, valueLabel(team.status), team.revision))
				row(id.value, "${team.shortName}  ${team.description}")
				row(id.value, TeamText.ITEM(valueLabel(team.joinPolicy), valueLabel(team.visibility)))
				if (member != null) {
					row(actor, valueLabel(member.kind))
					if (can(actor, team, "machine/place")) actions.add("represent")
					actions.add("personal")
					if (!leader) actions.add("leave")
				} else if (!archived && team.joinPolicy in listOf(JoinPolicy.OPEN, JoinPolicy.APPROVAL)) {
					actions.addAll(listOf("primary", "join"))
				}
				if (leader && !archived) actions.addAll(listOf("profile", "admission"))
			}

			TerminalTab.PEOPLE -> {
				if (member != null) {
					roster.rows(id).forEach {
						row(it.playerId, TeamText.DETAIL(number("MEM", it.id), valueLabel(it.kind), TeamText.ITEM(valueLabel(it.status), it.playerId.toString())))
					}
				}
				val invite = can(actor, team, "members/invite")
				invitations.values.filter { (val teamId, val playerId, val status, val expiresAt) ->
					teamId == id && (playerId == actor || invite) && status == InvitationStatus.PENDING && expiresAt > now()
				}.forEach {
					row(it.id, TeamText.INVITATION((if (it.inviterId == it.playerId) TeamText.APPLICATION else TeamText.INVITED)(), valueLabel(it.requestedKind), it.playerId.toString()))
				}
				actions.addAll(listOf("accept", "decline"))
				if (invite) actions.add("invite")
				if (leader) actions.addAll(listOf("transfer", "remove", "ban", "unban"))
			}

			TerminalTab.TREE -> {
				if (member == null) return null
				fun children(parent: UUID?, depth: Int) {
					for (dept in departments.values.filter { (val teamId, val parentId) -> teamId == id && parentId.orElse(null) == parent }) {
						row(dept.id, "  ".repeat(depth.coerceAtMost(10)) + "└ " + number("DEP", dept.id) + " " + dept.name)
						children(dept.id, depth + 1)
					}
				}
				children(null, 0)
				positions.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.POSITION("${number("POS", it.id)} ${it.name}")) }
				assignments.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.ASSIGNMENT(it.playerId.toString(), it.positionId.orElse(null)?.toString().orEmpty())) }
				projects.filterValues { it == id }.keys.forEach { row(it, TeamText.PROJECT(projectNames[it].orEmpty())) }
				if (manager) actions.addAll(organizationActions - "organization")
			}

			TerminalTab.ROLES -> {
				if (member == null) return null
				MachineAction.entries.forEach { row(it, TeamText.ACCESS(valueLabel(it), (if (canPerformMachineAction(actor, OwnerRef.Team(id), it)) TeamText.ALLOW else TeamText.DENY)())) }
				if (leader) {
					roles.values.filter { it.key.path.startsWith("role/${id.value}/") }.forEach { row(it.key, TeamText.record(it)) }
					roleBindings.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.record(it)) }
					grants.values.filter { it.teamId == id }.forEach { row(it.id, TeamText.ITEM(number("GR", it.id), TeamText.record(it))) }
					actions.addAll(accessActions - "grants")
				}
			}

			TerminalTab.ASSETS, TerminalTab.ARCHIVE -> {
				if (!viewAssets) return null
				assets.values.filter { it.owner == OwnerRef.Team(id) }.forEach {
					val state = (if (it.key in loaded) TeamText.ONLINE else TeamText.OFFLINE)()
					val description = Component.translatable(it.displayName)
						.append(" " + categories[it.key].orEmpty())
						.append(" ").append(assetPlans[it.key]?.let(::valueLabel) ?: Component.empty())
						.append(" " + locations[it.key].orEmpty())
					row(it.instanceId, TeamText.ASSET(TeamText.ITEM(number("EQ", it.key), valueLabel(it.status)), state, description))
				}
				for ([key, provider] in TeamExtensions.assets) {
					if (!permitted(actor, team, provider.permission)) continue
					try {
						provider.list(id, actor).filter { it.owner == OwnerRef.Team(id) && it.provider == key }.forEach {
							row(it.instanceId, TeamText.ASSET(key.toString(), it.status, it.displayName))
						}
					} catch (error: RuntimeException) {
						GTPM.LOGGER.error("Asset provider {} failed for team {}", key, id, error)
					}
				}
				actions.add("dispose")
				if (leader && !archived) actions.addAll(if (tab == TerminalTab.ARCHIVE) listOf("plan", "archive") else listOf("classify", "port", "offer"))
				if (archived) actions.add("offer")
				if (leader && archived) actions.add("recover")
				if (archived) {
					archiveJobs.filterValues { it == id }.keys.forEach { job ->
						row(job, TeamText.DETAIL(jobProviders.getValue(job).toString(), valueLabel(jobPolicies.getValue(job)), jobResults[job].orEmpty()))
					}
				}
			}

			TerminalTab.APPROVAL -> {
				if (member == null && !archived) return null
				approvals.values.filter { (val teamId, val requesterId) -> teamId == id && (reviewer || requesterId == actor) }.forEach {
					row(it.id, TeamText.DETAIL(TeamText.ITEM(number("REQ", it.id), it.requestType.toString()), valueLabel(it.status), TeamText.ITEM(execution[it.id]?.let(::valueLabel) ?: Component.empty(), it.payload)))
				}
				if (reviewer) actions.addAll(listOf("approve", "reject"))
				if (leader && !archived) actions.addAll(listOf("reviewer", "quorum"))
				if (approvals.values.any { (val teamId, val requesterId, val status) -> teamId == id && requesterId == actor && status == ApprovalStatus.PENDING }) actions.add("cancel")
			}

			TerminalTab.RELATIONS -> {
				if (member == null) return null
				groupLinks.values.filter { (val child, val parent) -> child == id || parent == id }.forEach {
					val other = if (it.child == id) it.parent else it.child
					row(other.value, TeamText.ITEM((if (it.active) TeamText.GROUP else TeamText.APPLICATION)(), teams[other]?.name.orEmpty()))
				}
				allianceMembers.values.filter { (val teamId, val alliance) -> teamId == id || alliances[alliance] == id }.forEach { (val alliance, val teamId, val active) ->
					val label = TeamText.ITEM(number("ALN", alliance), alliance.toString())
					row(alliance, TeamText.DETAIL(label, teamId.value.toString(), valueLabel(if (active) "active" else "pending")))
				}
				if (leader) actions.addAll(relationActions - "relations")
			}

			TerminalTab.EXTERNAL -> {
				if (member == null) return null
				bindings.current(id)?.let { link ->
					row(link.key, TeamText.DETAIL(link.provider.toString(), valueLabel(link.status), externalNames[link.key].orEmpty()))
					if (leader) bindings.candidate(link)?.let { row(it, TeamText.ITEM(valueLabel("candidate_pending"), it.toString())) }
					if (leader) externalFacts[link.key]?.forEach { [uuid, rank] -> row(uuid, TeamText.ITEM(valueLabel(rank.substringAfter('/')), uuid.toString())) }
				}
				if (leader) actions.addAll(bindingActions - "refuse") else actions.addAll(listOf("refuse", "allow"))
			}

			TerminalTab.AUDIT -> {
				if (!can(actor, team, "audit/view") && !(archived && leader)) return null
				audits.asReversed().filter { it.subject == id.asString() }.forEach { row(it.id, TeamText.ITEM(number("AUD", it.id), TeamText.record(it))) }
			}

			TerminalTab.RESEARCH -> {
				if (member == null) return null
				benefits.filterKeys { it.startsWith("${id.asString()}|") }.forEach { [key, value] -> row(key, TeamText.ITEM(key.substringAfterLast('|'), (if (value) TeamText.ALLOW else TeamText.DENY)())) }
				val policy = researchPolicy[id] ?: ResearchSharing.MEMBERS
				row(id.value, TeamText.ITEM(TerminalTab.label(TerminalTab.RESEARCH), valueLabel(policy)))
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
