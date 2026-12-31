package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import java.util.UUID

internal fun String.uuidOrNull(): UUID? = try {
	UUID.fromString(this).takeIf { it.toString().equals(this, true) }
} catch (_: IllegalArgumentException) {
	null
}

internal inline fun <reified E : Enum<E>> String.enumOrNull() = enumValues<E>().firstOrNull { it.name.equals(this, true) }

internal const val TEAM_ACTION = "gtpm.tooltip.team.action"

internal fun actionLabel(action: String): Component = Component.translatable("$TEAM_ACTION.$action")

@field:TransPrefix(valuePrefix = TEAM_ACTION)
@field:VariantEnUS("research", "Research policy")
@field:VariantZhCN("research", "科研策略")
@field:VariantEnUS("business", "Business request")
@field:VariantZhCN("business", "业务申请")
@field:VariantEnUS("profile", "Edit profile")
@field:VariantZhCN("profile", "编辑档案")
@field:VariantEnUS("admission", "Admission")
@field:VariantZhCN("admission", "加入策略")
@field:VariantEnUS("leave", "Leave")
@field:VariantZhCN("leave", "退出团队")
@field:VariantEnUS("primary", "Apply for primary")
@field:VariantZhCN("primary", "申请主职")
@field:VariantEnUS("join", "Apply part-time")
@field:VariantZhCN("join", "申请兼职")
@field:VariantEnUS("invite", "Invite")
@field:VariantZhCN("invite", "邀请")
@field:VariantEnUS("transfer", "Transfer")
@field:VariantZhCN("transfer", "移交队长")
@field:VariantEnUS("remove", "Remove")
@field:VariantZhCN("remove", "移除")
@field:VariantEnUS("ban", "Ban")
@field:VariantZhCN("ban", "封禁")
@field:VariantEnUS("unban", "Unban")
@field:VariantZhCN("unban", "解封")
@field:VariantEnUS("allow", "Allow sync")
@field:VariantZhCN("allow", "允许同步")
internal val teamActions = setOf(
	"info", "join", "primary", "invite", "leave", "transfer", "remove", "ban", "unban", "allow",
	"profile", "admission", "members", "assets", "inbox", "audit", "research", "business",
) + bindingActions + organizationActions + accessActions + relationActions + reviewActions + assetActions

/** Both menu and command requests resolve the actor on the server. */
internal fun TeamDirectory.act(server: MinecraftServer, actor: UUID, id: TeamId, revision: Long, action: String, input: String, requestId: UUID = UUID.randomUUID()): TeamResult<*> {
	if (id in isolated) return failure(TEAM_NOT_FOUND)
	val team = data.teams[id] ?: return failure(TEAM_NOT_FOUND)
	if (!visible(actor, team)) {
		val allowed = when (action) {
			"allow" -> bindings.current(id) != null && team.memberKey(actor) in data.exclusions && "${team.memberKey(actor)}|kicked" !in data.exclusions

			"acceptasset" -> when (val recipient = data.offers["$machines|$input"]) {
				is OwnerRef.Player -> recipient.playerId == actor
				is OwnerRef.Team -> data.teams[recipient.teamId]?.leader?.orElse(null) == actor
				else -> false
			}

			else -> false
		}
		if (!allowed) return failure(TEAM_NOT_FOUND)
	}
	if (input.length > 1024 || input.any(Char::isISOControl)) return failure(INVALID_ARGUMENT)
	if (revision != team.revision) return failure(STALE_REVISION)
	val args = input.trim().split(' ')
	val target = if (action == "allow" && input.isBlank()) actor else args.first().uuidOrNull()
	val leader = team.leader.orElse(null) == actor
	val member = roster.active(actor, id) != null
	fun show(value: Any) = TeamResult.Success(value, revision)
	if (action == "info") {
		return show(
			TeamText.DETAIL(
				TeamText.TEAM(team.name, team.id.value.toString(), revision),
				TeamText.ITEM(valueLabel(team.status), valueLabel(team.joinPolicy)),
				team.description,
			),
		)
	}
	if (action == "assets") {
		val assets = visibleAssets(actor, team)
		if (!canViewAsset(actor, team) && assets.none()) return failure(ACCESS_DENIED)
		val page = input.toIntOrNull()?.coerceIn(0, 1_000_000) ?: 0
		return show(
			assets.drop(page * 32).take(32)
				.map { (val instanceId, val status, val displayName) -> TeamText.ASSET(instanceId, valueLabel(status), Component.translatable(displayName)) }.toList(),
		)
	}
	if (team.status == TeamStatus.ARCHIVED && action in setOf("requests", "approve", "reject", "cancel")) return review(actor, team, action, args)
	if (action in assetActions) {
		if (team.status == TeamStatus.ARCHIVED && action !in listOf("dispose", "recover", "acceptasset", "offer")) return failure(TEAM_ARCHIVED)
		val needsReview = action == "archive" || action == "offer" ||
			(action == "dispose" && (team.status == TeamStatus.ARCHIVED || input.substringAfter(' ', "") == "public" || rule(id, GTPM.id("dispose")) == Rule.REVIEW))
		return if (needsReview) {
			request(actor, team, action, input, requestId)
		} else {
			assetAction(actor, team, action, input)
		}
	}
	if (team.status != TeamStatus.ACTIVE) return failure(TEAM_ARCHIVED)
	return when (action) {
		"join", "primary" -> applyOrInvite(actor, team, actor, if (action == "join") MembershipKind.PART_TIME else MembershipKind.PRIMARY)

		"invite" -> applyOrInvite(
			actor,
			team,
			target ?: return failure(INVALID_ARGUMENT),
			(args.getOrNull(1) ?: "primary").enumOrNull<MembershipKind>() ?: return failure(INVALID_ARGUMENT),
		)

		"leave" -> leave(actor, team, actor, false)

		"transfer" -> transferLeader(actor, team, target ?: return failure(INVALID_ARGUMENT))

		"remove", "ban" -> leave(actor, team, target ?: return failure(INVALID_ARGUMENT), action == "ban")

		"unban", "allow" -> {
			if (target == null) return failure(INVALID_ARGUMENT)
			if (action == "unban" && leader) {
				val memberKey = team.memberKey(target)
				data.bans.remove(memberKey)
				data.exclusions.remove("$memberKey|kicked")
			} else if (action == "allow" && target == actor) {
				val memberKey = team.memberKey(actor)
				if (bindings.current(id) == null || memberKey !in data.exclusions || "$memberKey|kicked" in data.exclusions) {
					return failure(ACCESS_DENIED)
				}
				data.exclusions.remove(memberKey)
				bindings.queue(id)
			} else {
				return failure(ACCESS_DENIED)
			}
			changed(actor, team, "member/$action", input)
		}

		"profile" -> {
			if (!leader) return failure(LEADER_REQUIRED)
			val parts = input.split('|', limit = 3).map(String::trim)
			if (!validName(parts[0]) || parts.getOrNull(1).orEmpty().length > 12 || parts.getOrNull(2).orEmpty().length > 512) return failure(INVALID_NAME)
			if (nameInUse(parts[0], id)) return failure(NAME_ALREADY_USED)
			changed(
				actor,
				team.copy(
					name = parts[0],
					shortName = parts.getOrElse(1) { team.shortName },
					description = parts.getOrElse(2) { team.description },
				),
				"team/profile",
				input,
			)
		}

		"admission" -> {
			if (!leader) return failure(LEADER_REQUIRED)
			val policy = args.first().enumOrNull<JoinPolicy>() ?: return failure(INVALID_ARGUMENT)
			val visibility = args.getOrNull(1)?.enumOrNull<TeamVisibility>() ?: return failure(INVALID_ARGUMENT)
			changed(actor, team.copy(joinPolicy = policy, visibility = visibility), "team/admission", input)
		}

		"members" -> if (member) show(roster.rows(id).map { TeamText.DETAIL(it.playerId.toString(), valueLabel(it.kind), valueLabel(it.status)) }) else failure(ACCESS_DENIED)

		"inbox" -> if (can(actor, team, "members/invite")) {
			show(
				data.invitations.values.filter { (val teamId, val status, val expiresAt) ->
					teamId == id && status == InvitationStatus.PENDING && expiresAt > now()
				}.map { (val id, val playerId, val requestedKind) -> TeamText.INVITATION(id.toString(), playerId.toString(), valueLabel(requestedKind)) },
			)
		} else {
			failure(ACCESS_DENIED)
		}

		"audit" -> if (can(actor, team, "audit/view")) show(data.audits.asReversed().filter { it.subject == id.asString() }.take(20)) else failure(ACCESS_DENIED)

		"research", "business" -> request(actor, team, action, input, requestId)

		in organizationActions -> organization(actor, team, action, input)

		in relationActions -> if (action == "rule" || action == "share") {
			request(actor, team, action, input, requestId)
		} else {
			relations(actor, team, action, input)
		}

		in reviewActions -> review(actor, team, action, args)

		in accessActions -> if (action in listOf("revoke", "grants")) {
			authorization(actor, team, action, input, requestId)
		} else {
			request(actor, team, action, input, requestId)
		}

		in bindingActions -> bindings.act(server, actor, team, action, args)

		else -> failure(UNKNOWN_OPERATION)
	}
}
