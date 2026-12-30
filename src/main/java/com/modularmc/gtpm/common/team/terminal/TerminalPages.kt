package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import com.google.common.collect.Lists

import java.util.UUID

private fun TeamDirectory.teamList(actor: UUID): Page = with(data) {
	val rows = teams.values.filter { visible(actor, it) }.sortedBy { it.name }.map { (val id, val name, val status, val joinPolicy) ->
		val member = roster.active(actor, id)
		Row(
			id.value.toString(),
			Component.literal(name),
			id,
			type = RowType.TEAM,
			code = number("ORG", id.asString()),
			subtitle = valueLabel(member?.kind ?: joinPolicy),
			state = valueLabel(status),
			category = if (member == null) "" else "joined",
		)
	}
	val offered = offers.mapNotNull { [key, receiver] ->
		(val owner, val instanceId, val displayName, val status) = assets[key] ?: return@mapNotNull null
		if (status !in setOf("ACTIVE", "HELD")) return@mapNotNull null
		val from = (owner as? OwnerRef.Team)?.teamId ?: return@mapNotNull null
		val source = teams[from]?.takeUnless { from in isolated } ?: return@mapNotNull null
		if (rule(from, GTPM.id("offer")) == Rule.DENY) return@mapNotNull null
		val accepts = when (receiver) {
			is OwnerRef.Player -> receiver.playerId == actor
			is OwnerRef.Team -> receiver.teamId !in isolated && teams[receiver.teamId]?.let { (val status, val leader) -> status == TeamStatus.ACTIVE && leader.orElse(null) == actor } == true
			else -> false
		}
		if (!accepts) return@mapNotNull null
		Row(
			instanceId,
			Component.translatable(displayName),
			offer = from,
			revision = source.revision,
			type = RowType.OFFER,
			code = number("EQ", key),
			subtitle = RecordLabel.RECEIVE(),
			state = RecordLabel.RECIPIENT(if (receiver is OwnerRef.Team) teams.getValue(receiver.teamId).name else TerminalText.PERSONAL()),
			icon = displayName,
		).apply { actions.add("acceptasset") }
	}
	Page(offered + rows, if (roster.primary(actor) == null) listOf("create") else emptyList())
}

private fun TeamDirectory.overview(actor: UUID, team: TeamRecord, server: MinecraftServer): Page {
	val id = team.id
	val relation = roster.relation(actor, id)
	val member = roster.active(actor, id)
	val archived = team.status == TeamStatus.ARCHIVED
	val leader = team.leader.orElse(null) == actor
	val assetCount = visibleAssets(actor, team).count()
	val hasExtensionAssets = TeamExtensions.assets.values.any { permitted(actor, team, it.permission) }
	val showAssets = assetCount > 0 || canViewAsset(actor, team) || hasExtensionAssets
	val summary = Row(
		id.value.toString(),
		Component.literal(team.name),
		code = data.number("ORG", id.asString()),
		subtitle = Component.literal(team.shortName),
		state = valueLabel(team.status),
	)
	with(summary.details) {
		add(RecordLabel.ADMISSION(valueLabel(team.joinPolicy)))
		add(RecordLabel.VISIBILITY(valueLabel(team.visibility)))
		if (member != null) {
			add(RecordLabel.JOINED(valueLabel(member.kind)))
			val members = roster.rows(id).filter { it.status == MembershipStatus.ACTIVE }
			val viewer = server.playerList.getPlayer(actor)
			val online = if (viewer == null) 0 else members.count { (val playerId) -> server.playerList.getPlayer(playerId)?.isInvisibleTo(viewer) == false }
			add(RecordLabel.SUMMARY(online, members.size))
			if (showAssets) add(RecordLabel.MACHINES(assetCount))
			add(RecordLabel.CREATED_AT(timeLabel(team.createdAt)))
			team.leader.orElse(null)?.let { add(RecordLabel.LEADER(server.playerName(it))) }
		} else if (relation != null) {
			add(RecordLabel.JOINED(TeamText.ITEM(valueLabel(relation.kind), valueLabel(relation.status))))
		}
		if (team.description.isNotBlank()) add(Component.literal(team.description))
	}
	val actions = buildList {
		if (relation != null) {
			if (!leader) add("leave")
		} else if (!archived && !blocked(id, actor) && team.joinPolicy in listOf(JoinPolicy.OPEN, JoinPolicy.APPROVAL)) {
			if (roster.primary(actor) == null) add("primary")
			add("join")
		}
		if (leader && !archived) addAll(listOf("profile", "admission"))
		val memberKey = team.memberKey(actor)
		if (!archived && bindings.current(id) != null && memberKey in data.exclusions && "$memberKey|kicked" !in data.exclusions) add("allow")
	}
	val rows = buildList {
		add(summary)
		if (!archived) {
			for (invitation in data.invitations.values) {
				(val teamId, val playerId, val status, val expiresAt) = invitation
				if (teamId != id || playerId != actor || status != InvitationStatus.PENDING || expiresAt <= now()) continue
				add(invitationRow(actor, team, invitation, server))
			}
		}
		val review = canReview(actor, team)
		if (review || member != null) {
			val count = data.approvals.values.count { (val teamId, val status, val requesterId) -> teamId == id && status == ApprovalStatus.PENDING && (review || requesterId == actor) }
			add(Row(TerminalTab.APPROVAL, TerminalTab.label(TerminalTab.APPROVAL), type = RowType.LINK, state = RecordLabel.PENDING(count)))
		}
		if (member != null) add(Row(TerminalTab.PEOPLE, TerminalTab.label(TerminalTab.PEOPLE), type = RowType.LINK, state = valueLabel(member.kind)))
		if (showAssets) {
			val target = if (archived) TerminalTab.ARCHIVE else TerminalTab.ASSETS
			add(Row(target, TerminalTab.label(target), type = RowType.LINK, subtitle = RecordLabel.MACHINES(assetCount)))
		}
	}
	return Page(rows, actions)
}

/** Only visible rows leave the server. Selecting a directory entry never selects a work identity. */
internal fun TeamDirectory.page(actor: UUID, team: TeamRecord?, tab: String, server: MinecraftServer): Page? {
	if (tab == TerminalTab.TEAMS) return teamList(actor)
	if (team == null) return null
	val id = team.id
	when (tab) {
		TerminalTab.OVERVIEW -> return overview(actor, team, server)

		TerminalTab.PEOPLE -> return people(actor, team, server)

		TerminalTab.ASSETS, TerminalTab.ARCHIVE -> return assetPage(actor, team, tab == TerminalTab.ARCHIVE)

		TerminalTab.APPROVAL -> return requests(actor, team, server)

		TerminalTab.AUDIT -> {
			if (!can(actor, team, "audit/view") && !(team.status == TeamStatus.ARCHIVED && team.leader.orElse(null) == actor)) return null
			val subject = id.asString()
			val events = data.audits.asReversed().filter { it.subject == subject }
			val rows = Lists.transform(events) { (val eventId = id, val actorId, val operation = action, val result, val reason, val at) ->
				val title = auditTitle(operation.path)
				Row(
					eventId.toString(),
					title,
					code = data.number("AUD", eventId),
					subtitle = if (actorId == SYSTEM) RecordLabel.SYSTEM() else Component.literal(server.playerName(actorId)),
					state = valueLabel(result),
					category = result,
				).apply {
					details.add(Component.literal(timeLabel(at)))
					details.add(Component.literal(operation.toString()))
					details.add(Component.literal(reason))
				}
			}
			return Page(rows, emptyList())
		}
	}
	if (tab == TerminalTab.EXTERNAL) {
		val link = bindings.current(id)
		val memberKey = team.memberKey(actor)
		val externalViewer = roster.relation(actor, id) != null ||
			(link != null && (actor in data.externalFacts[link.key].orEmpty() || (memberKey in data.exclusions && "$memberKey|kicked" !in data.exclusions)))
		return if (externalViewer) external(actor, team, server) else null
	}
	if (roster.active(actor, id) == null) return null
	return when (tab) {
		TerminalTab.TREE -> structure(actor, team, server)
		TerminalTab.ROLES -> access(actor, team, server)
		TerminalTab.RELATIONS -> relationships(actor, team)
		TerminalTab.RESEARCH -> research(actor, team)
		else -> null
	}
}

private val SYSTEM = UUID(0, 0)

private fun auditTitle(path: String): Component = when (path) {
	"approval/direct" -> FormLabel.DIRECT()

	"approval/submit" -> RecordLabel.REQUEST()

	"approval/execute", "business/execute" -> RecordLabel.PROCESS()

	"approval/expire" -> RecordLabel.EXPIRE()

	"asset/register" -> RecordLabel.REGISTER()

	"asset/remove" -> RecordLabel.REMOVE_ASSET()

	"asset/receive" -> RecordLabel.ACCEPT_ASSET()

	"asset/transfer" -> RecordLabel.TRANSFER_ASSET()

	"archive/asset" -> TerminalTab.label(TerminalTab.ARCHIVE)

	"archive/business" -> actionLabel("archive")

	"member/apply" -> RecordLabel.APPLY()

	"member/revoke" -> actionLabel("withdraw")

	"member/join" -> RecordLabel.JOIN()

	"binding/reconcile" -> RecordLabel.RECONCILE()

	"binding/unavailable" -> TeamMessage.error(TeamErrorCode.PROVIDER_UNAVAILABLE)

	"research/complete" -> RecordLabel.COMPLETE()

	"research/policy" -> actionLabel("research")

	"work/select" -> actionLabel("represent")

	else -> {
		val action = path.substringAfterLast('/')
		if (action in teamActions || action == "decline") actionLabel(action) else Component.literal(path)
	}
}

private fun TeamDirectory.research(actor: UUID, team: TeamRecord): Page = with(data) {
	val id = team.id
	val rows = buildList {
		val policy = researchPolicy[id] ?: ResearchSharing.MEMBERS
		val summary = Row(id.value.toString(), TerminalTab.label(TerminalTab.RESEARCH), subtitle = valueLabel(policy))
		researchScope[id]?.let { summary.details.add(RecordLabel.SCOPE(positions[it]?.name ?: projectNames[it] ?: it.toString())) }
		add(summary)
		val prefix = "${id.asString()}|"
		for ([key, value] in benefits) {
			if (key.startsWith(prefix)) {
				val permission = key.removePrefix(prefix)
				add(Row(permission, Component.literal(permission), subtitle = actionLabel("benefit"), state = (if (value) TeamText.ALLOW else TeamText.DENY)()))
			}
		}
		for ([key, page] in TeamExtensions.pages) {
			if (!permitted(actor, team, page.permission)) continue
			try {
				page.rows(id, actor).forEachIndexed { index, label ->
					add(Row("$key#$index", label, subtitle = Component.literal(key.toString())))
				}
			} catch (error: RuntimeException) {
				GTPM.LOGGER.error("Team page {} failed for {}", key, id, error)
			}
		}
	}
	val actions = buildList {
		if (team.leader.orElse(null) == actor) {
			addAll(listOf("research", "benefit"))
			if (TeamExtensions.operations.values.any { permitted(actor, team, it.permission) }) add("business")
		}
	}
	Page(rows, actions)
}
