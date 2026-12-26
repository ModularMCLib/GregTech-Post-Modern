package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

@field:TransVariants(
	keyPrefix = TEAM_ACTION,
	value = [
		Variant("parent", "Request affiliation", [Translation(ZH_CN, "申请隶属")]),
		Variant("attach", "Attach", [Translation(ZH_CN, "接纳下属")]),
		Variant("detach", "Detach", [Translation(ZH_CN, "解除隶属")]),
		Variant("rule", "Rule", [Translation(ZH_CN, "制度")]),
		Variant("alliance", "Alliance", [Translation(ZH_CN, "新建联盟")]),
		Variant("sign", "Sign", [Translation(ZH_CN, "申请参盟")]),
		Variant("admit", "Admit team", [Translation(ZH_CN, "批准参盟")]),
		Variant("exit", "Exit", [Translation(ZH_CN, "退出联盟")]),
		Variant("share", "Share", [Translation(ZH_CN, "联盟共享")]),
	],
)
internal val relationActions = setOf("parent", "attach", "detach", "rule", "alliance", "sign", "admit", "exit", "share", "relations")

/** Parent rules are evaluated from the root. A local rule survives detaching a subtree. */
internal fun TeamDirectory.ancestry(team: TeamId): List<TeamId> {
	val seen = ObjectOpenHashSet<TeamId>()
	return generateSequence(team) { child -> data.groupLinks.values.firstOrNull { it.child == child && it.active }?.parent }
		.takeWhile(seen::add).toList().asReversed()
}

internal fun TeamDirectory.rule(team: TeamId, action: ResourceLocation): Rule {
	if (data.rules.isEmpty()) return Rule.INHERIT
	if (data.groupLinks.isEmpty()) return data.rules["${team.asString()}|$action"] ?: Rule.INHERIT
	return ancestry(team).firstNotNullOfOrNull { data.rules["${it.asString()}|$action"] } ?: Rule.INHERIT
}

internal fun TeamDirectory.shares(team: TeamId, actor: UUID, permission: ResourceLocation, scope: String): Boolean {
	if (scope.isBlank() || data.shares.isEmpty()) return false
	return data.allianceMembers.values.any { link ->
		link.teamId == team && link.active && "${link.alliance}|${team.asString()}|$permission|$scope" in data.shares &&
			roster.memberships(actor).any { data.allianceMembers["${link.alliance}|${it.teamId.asString()}"]?.active == true }
	}
}

internal fun TeamDirectory.relations(actor: UUID, team: TeamRecord, action: String, input: String): TeamResult<*> = with(data) {
	val id = team.id
	if (action == "relations" && roster.active(actor, id) != null) {
		return TeamResult.Success(
			groupLinks.values.filter { (val parent, val child) -> parent == id || child == id } + allianceMembers.values.filter { (val teamId, val alliance) -> teamId == id || alliances[alliance] == id },
			team.revision,
		)
	}
	if (team.leader.orElse(null) != actor) return failure(LEADER_REQUIRED)
	val args = input.split(' ')
	val first = args[0]
	val second = args.getOrNull(1)
	val other = first.uuidOrNull()?.let(TeamId::nativeTeam)
	val key = ResourceLocation.tryParse(first) ?: return failure(INVALID_ARGUMENT)
	val memberKey = "$key|${id.asString()}"
	when (action) {
		"parent" -> {
			if (other == null || teams[other]?.let { it.status == TeamStatus.ACTIVE && visible(actor, it) } != true || id in ancestry(other)) return failure(CONFLICT)
			groupLinks.values.removeIf { (val child, val active) -> child == id && !active }
			val link = GroupLink(UUID.randomUUID(), other, id, false, team.revision + 1)
			groupLinks[link.id] = link
		}

		"attach" -> {
			val pending = groupLinks.values.singleOrNull { (val active, val parent, val child) -> !active && parent == id && child == other } ?: return failure(INVALID_ARGUMENT)
			if (pending.child in ancestry(id) || teams[pending.child]?.revision != pending.revision ||
				teams[pending.child]?.status != TeamStatus.ACTIVE
			) {
				return failure(STALE_REVISION)
			}
			groupLinks.values.removeIf { it.child == pending.child }
			groupLinks[pending.id] = pending.copy(active = true, revision = pending.revision + 1)
			changed(actor, teams.getValue(pending.child), "group/attach", id.asString())
		}

		"detach" -> {
			val link = groupLinks.values.firstOrNull { (val parent, val child) -> (child == id && parent == other) || (parent == id && child == other) }
				?: return failure(INVALID_ARGUMENT)
			groupLinks.remove(link.id)
			changed(actor, teams.getValue(other!!), "group/detach", id.asString())
		}

		"rule" -> {
			val mode = second?.enumOrNull<Rule>() ?: return failure(INVALID_ARGUMENT)
			val path = "${id.asString()}|$key"
			if (mode == Rule.INHERIT) rules.remove(path) else rules[path] = mode
		}

		"alliance" -> {
			if (alliances.putIfAbsent(key, id) != null) return failure(CONFLICT)
			number("ALN", key)
			allianceMembers[memberKey] = AllianceMember(key, id, true, 1)
		}

		"sign" -> {
			if (key !in alliances || allianceMembers[memberKey]?.active == true) return failure(CONFLICT)
			allianceMembers[memberKey] = AllianceMember(key, id, false, team.revision + 1)
		}

		"admit" -> {
			if (alliances[key] != id) return failure(ACCESS_DENIED)
			val target = second?.uuidOrNull()?.let(TeamId::nativeTeam) ?: return failure(INVALID_ARGUMENT)
			val path = "$key|${target.asString()}"
			val entry = allianceMembers[path] ?: return failure(INVALID_ARGUMENT)
			val accepting = teams[target] ?: return failure(TEAM_NOT_FOUND)
			if (entry.active || accepting.status != TeamStatus.ACTIVE || entry.revision != accepting.revision) return failure(STALE_REVISION)
			allianceMembers[path] = entry.copy(active = true, revision = entry.revision + 1)
			changed(actor, accepting, "alliance/admit", first)
		}

		"exit" -> {
			if (memberKey !in allianceMembers) return failure(INVALID_ARGUMENT)
			if (alliances[key] == id) {
				val successor = allianceMembers.values.firstOrNull { (val alliance, val teamId, val active) -> alliance == key && teamId != id && active }
				if (successor == null) {
					alliances.remove(key)
					codes.remove("ALN|$key")
					allianceMembers.values.removeIf { it.alliance == key }
				} else {
					alliances[key] = successor.teamId
				}
			}
			allianceMembers.remove(memberKey)
			shares.removeIf { it.startsWith("$memberKey|") }
		}

		"share" -> {
			if (allianceMembers[memberKey]?.active != true || args.size != 4 || args[2].isBlank()) return failure(INVALID_ARGUMENT)
			val permission = ResourceLocation.tryParse(args[1]) ?: return failure(INVALID_ARGUMENT)
			if (permission.path !in setOf("machine/view", "machine/insert", "machine/extract", "asset/view", "research/read")) return failure(ACCESS_DENIED)
			val path = "$memberKey|$permission|${args[2]}"
			when (args[3]) {
				"allow" -> shares.add(path)
				"deny" -> shares.remove(path)
				else -> return failure(INVALID_ARGUMENT)
			}
		}

		else -> return failure(UNKNOWN_OPERATION)
	}
	changed(actor, team, "relations/$action", input)
}
