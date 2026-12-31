package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*
import com.modularmc.gtpm.integration.team.ExternalTeams

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.neoforged.neoforge.server.ServerLifecycleHooks

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import org.slf4j.LoggerFactory

import java.util.UUID

internal enum class ArchiveBinding { PAUSE, TRACK, UNBIND }

@field:TransPrefix(valuePrefix = TEAM_ACTION)
@field:VariantEnUS("bind", "Bind")
@field:VariantZhCN("bind", "绑定")
@field:VariantEnUS("binding", "Binding")
@field:VariantZhCN("binding", "绑定策略")
@field:VariantEnUS("pause", "Pause")
@field:VariantZhCN("pause", "暂停")
@field:VariantEnUS("resume", "Resume")
@field:VariantZhCN("resume", "恢复绑定")
@field:VariantEnUS("unbind", "Unbind")
@field:VariantZhCN("unbind", "解绑")
@field:VariantEnUS("candidate", "Candidate")
@field:VariantZhCN("candidate", "队长候选")
@field:VariantEnUS("refuse", "Decline sync")
@field:VariantZhCN("refuse", "拒绝同步")
internal val bindingActions = setOf("bind", "binding", "pause", "resume", "unbind", "candidate", "refuse")

internal val ExternalBinding.key get() = "$provider|$externalId"

internal class TeamBindings(private val directory: TeamDirectory) {
	private val data = directory.data
	private val roster = directory.roster
	private val pending = ObjectOpenHashSet<String>()

	fun current(id: TeamId) = data.externalBindings.values.firstOrNull { (val teamId, val status) -> teamId == id && status != ExternalBindingStatus.UNBOUND }

	/** A verified officer may invite. Titles never imply ownership or delegation. */
	fun officer(team: TeamRecord, actor: UUID): Boolean {
		val link = current(team.id) ?: return false
		if (link.key !in data.verified || team.memberKey(actor) in data.exclusions) return false
		return data.externalFacts[link.key]?.get(actor) == "member/officer"
	}

	fun queue(id: TeamId) {
		current(id)?.let { pending.add(it.key) }
	}

	fun start(serverInstance: MinecraftServer) {
		registerProviders()
		for (binding in data.externalBindings.values) {
			if (binding.teamId !in directory.isolated && binding.status == ExternalBindingStatus.ACTIVE) {
				refresh(serverInstance, binding)
			}
		}
	}

	fun tick(server: MinecraftServer) {
		if (server.tickCount % 1200 == 0) pending.addAll(data.externalBindings.keys)
		if (pending.isEmpty()) return
		val batch = pending.toList()
		pending.clear()
		for (key in batch) {
			val binding = data.externalBindings[key] ?: continue
			if (binding.teamId in directory.isolated || binding.status != ExternalBindingStatus.ACTIVE) continue
			refresh(server, binding)
		}
	}

	private fun read(server: MinecraftServer, key: ResourceLocation, externalId: String): ExternalRoster? {
		val source = TeamProviderRegistry[key] ?: return null
		val snapshot = try {
			source.snapshot(server, externalId)
		} catch (error: RuntimeException) {
			LOGGER.warn("Failed to read team {} from {}", externalId, key, error)
			null
		} ?: return null
		if (!snapshot.complete || snapshot.externalId != externalId || snapshot.provider != key) return null
		val ids = ObjectOpenHashSet<UUID>()
		if (snapshot.members.any { !ids.add(it.playerId) }) return null
		return snapshot
	}

	private fun refresh(server: MinecraftServer, binding: ExternalBinding) {
		val snapshot = read(server, binding.provider, binding.externalId)
		if (snapshot == null) {
			if (suspendSource(binding)) record(binding, "unavailable")
			return
		}
		reconcile(binding, snapshot)
	}

	private fun suspendSource(binding: ExternalBinding): Boolean {
		var changed = data.verified.remove(binding.key)
		for (row in roster.rows(binding.teamId)) {
			if (row.source == binding.provider && row.status == MembershipStatus.ACTIVE) {
				data.memberships[row.id] = row.suspendMembership()
				roster.clearSelection(row)
				changed = true
			}
		}
		return changed
	}

	private fun record(binding: ExternalBinding, reason: String) {
		val team = data.teams.getValue(binding.teamId)
		if (team.status == TeamStatus.ARCHIVED) {
			directory.audit(SYSTEM, team.id.asString(), "binding/$reason", binding.key, team.revision)
		} else {
			directory.changed(SYSTEM, team, "binding/$reason", binding.key)
		}
	}

	private fun reconcile(binding: ExternalBinding, snapshot: ExternalRoster) {
		val key = binding.key
		val old = data.externalRevisions[key] ?: 0L
		if (old > 0L && snapshot.revision < old) {
			if (suspendSource(binding) || key !in data.verified) record(binding, "revision_rollback")
			return
		}
		val team = data.teams.getValue(binding.teamId)
		val facts = Object2ObjectOpenHashMap<UUID, String>()
		for (member in snapshot.members) facts[member.playerId] = (if (member.formal) "member/" else "relation/") + member.role
		val preferred = snapshot.preferredLeader.orElse(null)
		data.verified.add(key)
		var changed = data.externalFacts.put(key, facts) != facts || data.externalNames[key] != snapshot.name
		data.externalNames[key] = snapshot.name
		data.externalRevisions[key] = snapshot.revision
		if (data.externalLeaders[key] != preferred) {
			if (preferred == null) data.externalLeaders.remove(key) else data.externalLeaders[key] = preferred
			data.rejectedLeaders.remove(key)
			changed = true
		}
		if (team.status == TeamStatus.ACTIVE) {
			for (row in roster.rows(team.id)) {
				if (row.source != binding.provider) continue
				val fact = facts[row.playerId]
				if (fact == null || !fact.startsWith("member/")) {
					roster.end(row)
					changed = true
				} else {
					val restored = row.restore().copy(role = fact.substringAfter('/'))
					if (restored != row) {
						data.memberships[row.id] = restored
						changed = true
					}
				}
			}
			for (member in snapshot.members) {
				val player = member.playerId
				val memberKey = team.memberKey(player)
				if (!member.formal || directory.blocked(team.id, player) || memberKey in data.exclusions || "$memberKey|kicked" in data.exclusions) continue
				if (roster.relation(player, team.id) != null) continue
				val kind = if (roster.primary(player) == null) MembershipKind.PRIMARY else MembershipKind.PART_TIME
				roster.add(MembershipRecord.active(player, team.id, kind, now()).copy(source = binding.provider, role = member.role))
				changed = true
			}
		}
		if (changed || binding.lastSuccess == 0L) {
			data.externalBindings[key] = binding.copy(revision = binding.revision + 1, lastSuccess = now())
			record(binding, "reconcile")
		}
	}

	fun archive(binding: ExternalBinding) {
		when (data.archiveBindings[binding.teamId] ?: ArchiveBinding.PAUSE) {
			ArchiveBinding.TRACK -> Unit
			ArchiveBinding.PAUSE -> pause(binding)
			ArchiveBinding.UNBIND -> unlink(binding)
		}
	}

	private fun pause(binding: ExternalBinding) {
		suspendSource(binding)
		data.externalBindings[binding.key] = binding.copy(status = ExternalBindingStatus.PAUSED, revision = binding.revision + 1)
	}

	private fun unlink(binding: ExternalBinding) {
		for (row in roster.rows(binding.teamId)) if (row.source == binding.provider) roster.end(row)
		val key = binding.key
		data.verified.remove(key)
		data.externalFacts.remove(key)
		data.externalRevisions.remove(key)
		data.externalNames.remove(key)
		data.externalLeaders.remove(key)
		data.rejectedLeaders.remove(key)
		data.externalBindings.remove(key)
	}

	fun act(server: MinecraftServer, actor: UUID, team: TeamRecord, action: String, args: List<String>): TeamResult<*> {
		val binding = current(team.id)
		if (action == "refuse") {
			if (binding == null || actor !in data.externalFacts[binding.key].orEmpty()) return failure(TEAM_NOT_FOUND)
			if (team.memberKey(actor) in data.exclusions) return TeamResult.Success(binding.key, team.revision)
			data.exclusions.add(team.memberKey(actor))
			roster.relation(actor, team.id)?.takeIf { it.source == binding.provider }?.let(roster::end)
			return directory.changed(actor, team, "binding/refuse", binding.key)
		}
		if (team.leader.orElse(null) != actor) return failure(LEADER_REQUIRED)
		if (action == "bind") {
			val provider = ResourceLocation.tryParse(args[0]) ?: return failure(INVALID_ARGUMENT)
			val external = args.getOrNull(1) ?: return failure(INVALID_ARGUMENT)
			if (external.isBlank() || provider == TeamId.NATIVE_PROVIDER) return failure(INVALID_ARGUMENT)
			if (binding?.key == "$provider|$external") return TeamResult.Success(binding.key, team.revision)
			if (binding != null || "$provider|$external" in data.externalBindings) return failure(EXTERNAL_BINDING_CONFLICT)
			val snapshot = read(server, provider, external) ?: return failure(PROVIDER_UNAVAILABLE)
			if (snapshot.preferredLeader.orElse(null) != actor || snapshot.members.none { (val formal, val playerId) -> formal && playerId == actor }) return failure(ACCESS_DENIED)
			val link = ExternalBinding(provider, external, team.id, ExternalBindingStatus.ACTIVE, 0, 0)
			data.externalBindings[link.key] = link
			reconcile(link, snapshot)
			return directory.changed(actor, data.teams.getValue(team.id), "binding/bind", link.key)
		}
		if (binding == null) return failure(TEAM_NOT_FOUND)
		when (action) {
			"pause" -> pause(binding)

			"resume" -> {
				val link = binding.copy(status = ExternalBindingStatus.ACTIVE, revision = binding.revision + 1)
				data.externalBindings[link.key] = link
				refresh(server, link)
			}

			"unbind" -> {
				val snapshot = read(server, binding.provider, binding.externalId)
				if (snapshot != null && binding.status != ExternalBindingStatus.PAUSED && snapshot.preferredLeader.orElse(null) != actor) {
					return failure(ACCESS_DENIED)
				}
				unlink(binding)
			}

			"binding" -> {
				if (args[0].isEmpty()) return TeamResult.Success(TeamText.DETAIL(binding.key, valueLabel(binding.status), TeamText.ITEM(data.externalNames[binding.key].orEmpty(), candidate(binding)?.toString().orEmpty())), team.revision)
				data.archiveBindings[team.id] = args[0].enumOrNull<ArchiveBinding>() ?: return failure(INVALID_ARGUMENT)
			}

			"candidate" -> {
				val target = args[0].uuidOrNull() ?: return failure(INVALID_ARGUMENT)
				if (candidate(binding) != target) return failure(LEADERSHIP_TARGET_INVALID)
				val snapshot = read(server, binding.provider, binding.externalId) ?: return failure(PROVIDER_UNAVAILABLE)
				if (snapshot.preferredLeader.orElse(null) != target || snapshot.members.none { (val formal, val playerId) -> formal && playerId == target }) return failure(STALE_REVISION)
				when (args.getOrNull(1)) {
					"accept" -> return directory.transferLeader(actor, team, target)
					"decline" -> data.rejectedLeaders[binding.key] = target
					else -> return failure(INVALID_ARGUMENT)
				}
			}

			else -> return failure(UNKNOWN_OPERATION)
		}
		return directory.changed(actor, data.teams.getValue(team.id), "binding/$action", binding.key)
	}

	fun candidate(binding: ExternalBinding) = data.externalLeaders[binding.key]?.takeIf {
		binding.key in data.verified && data.rejectedLeaders[binding.key] != it &&
			data.teams[binding.teamId]?.leader?.orElse(null) != it && roster.active(it, binding.teamId)?.kind == MembershipKind.PRIMARY
	}

	companion object {
		private val SYSTEM = UUID(0L, 0L)
		private val LOGGER = LoggerFactory.getLogger(TeamBindings::class.java)

		internal fun registerProviders() {
			ExternalTeams.register { provider, externalId ->
				val server = ServerLifecycleHooks.getCurrentServer() ?: return@register
				server.execute {
					if (server.isRunning) TeamDirectory.get(server).bindings.pending.add("$provider|$externalId")
				}
			}
		}
	}
}
