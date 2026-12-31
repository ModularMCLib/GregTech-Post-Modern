package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.UUID

@field:TransPrefix(valuePrefix = TEAM_ACTION)
@field:VariantEnUS("parent", "Request affiliation")
@field:VariantZhCN("parent", "申请隶属")
@field:VariantEnUS("attach", "Attach")
@field:VariantZhCN("attach", "接纳下属")
@field:VariantEnUS("detach", "Detach")
@field:VariantZhCN("detach", "解除隶属")
@field:VariantEnUS("rule", "Rule")
@field:VariantZhCN("rule", "制度")
@field:VariantEnUS("alliance", "Alliance")
@field:VariantZhCN("alliance", "新建联盟")
@field:VariantEnUS("sign", "Sign")
@field:VariantZhCN("sign", "申请参盟")
@field:VariantEnUS("admit", "Admit team")
@field:VariantZhCN("admit", "批准参盟")
@field:VariantEnUS("exit", "Exit")
@field:VariantZhCN("exit", "退出联盟")
@field:VariantEnUS("share", "Share")
@field:VariantZhCN("share", "联盟共享")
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
		val prefix = "${link.alliance}|${team.asString()}|$permission|"
		link.teamId == team && link.active && ("$prefix$scope" in data.shares || "$prefix*" in data.shares) &&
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
	fun parsedKey(): ResourceLocation? = ResourceLocation.tryParse(first)?.takeIf { it.path.isNotEmpty() }
	when (action) {
		"parent" -> {
			if (other == null || other in isolated || teams[other]?.let { it.status == TeamStatus.ACTIVE && visible(actor, it) } != true || id in ancestry(other)) return failure(CONFLICT)
			groupLinks.values.removeIf { (val child, val active) -> child == id && !active }
			val link = GroupLink(UUID.randomUUID(), other, id, false, team.revision + 1)
			groupLinks[link.id] = link
		}

		"attach" -> {
			val pending = groupLinks.values.singleOrNull { (val active, val parent, val child) -> !active && parent == id && child == other } ?: return failure(INVALID_ARGUMENT)
			if (pending.child in isolated) return failure(TEAM_NOT_FOUND)
			if (pending.child in ancestry(id) || teams[pending.child]?.revision != pending.revision ||
				teams[pending.child]?.status != TeamStatus.ACTIVE
			) {
				return failure(STALE_REVISION)
			}
			val replaced = groupLinks.values.filter { it.child == pending.child && it.active && it.parent != id }
			for (old in replaced) {
				extensionFields.keys.removeIf { it.endsWith("|${DataScope.RELATION}|${old.id}") }
				teams[old.parent]?.let { changed(actor, it, "group/detach", pending.child.asString()) }
			}
			groupLinks.values.removeIf { it.child == pending.child }
			groupLinks[pending.id] = pending.copy(active = true, revision = pending.revision + 1)
			changed(actor, teams.getValue(pending.child), "group/attach", id.asString())
		}

		"detach" -> {
			val link = groupLinks.values.firstOrNull { (val parent, val child) -> (child == id && parent == other) || (parent == id && child == other) }
				?: return failure(INVALID_ARGUMENT)
			groupLinks.remove(link.id)
			extensionFields.keys.removeIf { it.endsWith("|${DataScope.RELATION}|${link.id}") }
			changed(actor, teams.getValue(other!!), "group/detach", id.asString())
		}

		"rule" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			val mode = second?.enumOrNull<Rule>() ?: return failure(INVALID_ARGUMENT)
			val path = "${id.asString()}|$key"
			if (mode == Rule.INHERIT) rules.remove(path) else rules[path] = mode
		}

		"alliance" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			val memberKey = "$key|${id.asString()}"
			if (alliances.putIfAbsent(key, id) != null) return failure(CONFLICT)
			number("ALN", key)
			allianceMembers[memberKey] = AllianceMember(key, id, true, 1)
		}

		"sign" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			val memberKey = "$key|${id.asString()}"
			if (key !in alliances || allianceMembers[memberKey]?.active == true) return failure(CONFLICT)
			allianceMembers[memberKey] = AllianceMember(key, id, false, team.revision + 1)
		}

		"admit" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			if (alliances[key] != id) return failure(ACCESS_DENIED)
			val target = second?.uuidOrNull()?.let(TeamId::nativeTeam) ?: return failure(INVALID_ARGUMENT)
			if (target in isolated) return failure(TEAM_NOT_FOUND)
			val path = "$key|${target.asString()}"
			val entry = allianceMembers[path] ?: return failure(INVALID_ARGUMENT)
			val accepting = teams[target] ?: return failure(TEAM_NOT_FOUND)
			if (entry.active || accepting.status != TeamStatus.ACTIVE || entry.revision != accepting.revision) return failure(STALE_REVISION)
			allianceMembers[path] = entry.copy(active = true, revision = entry.revision + 1)
			changed(actor, accepting, "alliance/admit", first)
		}

		"exit" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			val memberKey = "$key|${id.asString()}"
			if (memberKey !in allianceMembers) return failure(INVALID_ARGUMENT)
			if (alliances[key] == id) {
				val successor = allianceMembers.values
					.filter { (val alliance, val teamId, val active) -> alliance == key && teamId != id && active && teamId !in isolated }
					.minByOrNull { it.teamId.asString() }
				if (successor == null) {
					alliances.remove(key)
					codes.remove("ALN|$key")
					allianceMembers.values.removeIf { it.alliance == key }
				} else {
					alliances[key] = successor.teamId
					teams[successor.teamId]?.let { changed(actor, it, "alliance/lead", first) }
				}
			}
			allianceMembers.remove(memberKey)
			shares.removeIf { it.startsWith("$memberKey|") }
		}

		"share" -> {
			val key = parsedKey() ?: return failure(INVALID_ARGUMENT)
			val memberKey = "$key|${id.asString()}"
			if (allianceMembers[memberKey]?.active != true || args.size != 4 || args[2].isBlank()) return failure(INVALID_ARGUMENT)
			val permission = parsePermissionKey(args[1]) ?: return failure(INVALID_ARGUMENT)
			if (permission.namespace != GTPM.MOD_ID || permission.path !in setOf("machine/view", "machine/insert", "machine/extract", "asset/view", "research/read")) return failure(ACCESS_DENIED)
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
