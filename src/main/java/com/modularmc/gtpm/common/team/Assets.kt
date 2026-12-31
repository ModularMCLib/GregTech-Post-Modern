package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.util.Locale
import java.util.UUID

@field:TransPrefix(valuePrefix = TEAM_ACTION)
@field:VariantEnUS("dispose", "Dispose")
@field:VariantZhCN("dispose", "处置资产")
@field:VariantEnUS("plan", "Plan")
@field:VariantZhCN("plan", "归档计划")
@field:VariantEnUS("archive", "Archive")
@field:VariantZhCN("archive", "归档")
@field:VariantEnUS("classify", "Classify")
@field:VariantZhCN("classify", "分类")
@field:VariantEnUS("port", "Port")
@field:VariantZhCN("port", "自动化端口")
@field:VariantEnUS("offer", "Offer")
@field:VariantZhCN("offer", "提交移交")
@field:VariantEnUS("acceptasset", "Accept asset")
@field:VariantZhCN("acceptasset", "接收资产")
@field:VariantEnUS("recover", "Recover")
@field:VariantZhCN("recover", "恢复团队")
internal val assetActions = setOf("plan", "archive", "recover", "dispose", "offer", "acceptasset", "classify", "port")
internal val machines = GTPM.id("machines")
internal val AssetSummary.key get() = "$provider|$instanceId"

internal fun MetaMachine.location() = "${requireNotNull(level).dimension().location()}|${blockPos.asLong()}"

private fun locationOccupiedBySameInstance(server: MinecraftServer, encoded: String, instanceId: UUID): Boolean {
	val sep = encoded.lastIndexOf('|')
	if (sep <= 0) return true
	val dimId = ResourceLocation.tryParse(encoded.substring(0, sep)) ?: return true
	val posLong = encoded.substring(sep + 1).toLongOrNull() ?: return true
	val level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId)) ?: return true
	val pos = BlockPos.of(posLong)
	if (!level.isLoaded(pos)) return true
	val existing = level.getBlockEntity(pos) as? MetaMachine
	return existing != null && !existing.isRemoved && existing.assetInstanceId == instanceId
}

/** The directory owns transfer decisions even while the corresponding chunk is unloaded. */
object MachineAssets {
	@JvmStatic
	fun load(machine: MetaMachine): OwnerRef? {
		val server = (machine.level as? ServerLevel)?.server ?: return machine.ownerRef
		val original = machine.ownerRef ?: return null
		val directory = TeamDirectory.get(server)
		val data = directory.data
		val id = machine.assetInstanceId.toString()
		val key = "$machines|$id"
		val location = machine.location()
		val previous = data.locations.putIfAbsent(key, location)
		if (previous != null && previous != location) {
			if (locationOccupiedBySameInstance(server, previous, machine.assetInstanceId)) return null
			data.locations[key] = location
		}
		val asset = data.assets[key]
		if (asset == null) {
			data.number("EQ", key)
			data.assets[key] = AssetSummary(machines, id, original, machine.definition.descriptionId, "ACTIVE", 1)
			directory.recordAssetEvent(original, "asset/register", id)
		}
		directory.loaded[key] = machine
		return asset?.owner ?: original
	}

	@JvmStatic
	fun unload(machine: MetaMachine, destroyed: Boolean) {
		val level = machine.level as? ServerLevel ?: return
		val directory = TeamDirectory.get(level.server)
		val key = "$machines|${machine.assetInstanceId}"
		directory.loaded.remove(key, machine)
		if (!destroyed || directory.data.locations[key] != machine.location()) return
		val asset = directory.data.assets.remove(key) ?: return
		directory.data.codes.remove("EQ|$key")
		directory.data.locations.remove(key)
		directory.clearPolicy(key)
		directory.recordAssetEvent(asset.owner, "asset/remove", asset.instanceId)
	}

	@JvmStatic
	fun allows(machine: MetaMachine, actor: UUID, action: MachineAction): Boolean {
		val level = machine.level as? ServerLevel ?: return false
		val directory = TeamDirectory.get(level.server)
		val key = "$machines|${machine.assetInstanceId}"
		val asset = directory.data.assets[key] ?: return false
		if (asset.owner != machine.ownerRef || directory.data.locations[key] != machine.location()) return false
		val id = (asset.owner as? OwnerRef.Team)?.teamId ?: return directory.canPerformMachineAction(actor, asset.owner, action, asset.instanceId)
		val team = directory.data.teams[id] ?: return false
		if (id in directory.isolated) return false
		if (asset.status == "PUBLIC" && action in publicActions) return true
		if (asset.status == "FROZEN") return false
		if (team.status == TeamStatus.ARCHIVED) {
			if (asset.status == "HELD" && action == MachineAction.VIEW) return directory.canViewAsset(actor, team, asset.instanceId)
			if (action !in resourceActions) return false
			val access = "${team.memberKey(actor)}|${action.name}"
			return directory.data.archiveAllows(access) || directory.data.archiveAllows("$access|${asset.instanceId}")
		}
		return directory.canPerformMachineAction(actor, asset.owner, action, asset.instanceId)
	}

	@JvmStatic
	@JvmOverloads
	fun canStart(machine: MetaMachine, privateChannel: Boolean = false): Boolean {
		val level = machine.level as? ServerLevel ?: return true
		val owner = machine.ownerRef as? OwnerRef.Team ?: return !privateChannel || machine.ownerRef is OwnerRef.Player
		val directory = TeamDirectory.get(level.server)
		val row = directory.data.assets["$machines|${machine.assetInstanceId}"] ?: return false
		if (row.owner != owner || owner.teamId in directory.isolated || directory.data.locations[row.key] != machine.location()) return false
		val team = directory.data.teams[owner.teamId] ?: return false
		return (!privateChannel && row.status == "PUBLIC") || (row.status == "ACTIVE" && team.status == TeamStatus.ACTIVE)
	}

	private val publicActions = setOf(MachineAction.VIEW, MachineAction.RUN, MachineAction.INSERT, MachineAction.EXTRACT, MachineAction.CONFIGURE, MachineAction.BREAK)
	internal val resourceActions = setOf(MachineAction.INSERT, MachineAction.EXTRACT)
}

internal fun TeamSavedData.archiveViewer(team: TeamRecord, actor: UUID) = archiveAllows(team.memberKey(actor))

internal fun TeamSavedData.hasArchivedAssets(team: TeamRecord, actor: UUID): Boolean {
	if (archiveViewer(team, actor)) return true
	val prefix = "${team.memberKey(actor)}|asset|"
	return archiveAccess.keys.any { key ->
		key.startsWith(prefix) && archiveAllows(key) && assets["$machines|${key.removePrefix(prefix)}"]?.owner == OwnerRef.Team(team.id)
	}
}

internal fun TeamDirectory.canViewAsset(actor: UUID, team: TeamRecord, instance: String = "") = when (team.status) {
	TeamStatus.ACTIVE -> can(actor, team, "asset/view", instance)
	TeamStatus.ARCHIVED -> data.archiveViewer(team, actor) || (instance.isNotEmpty() && data.archiveAllows("${team.memberKey(actor)}|asset|$instance"))
}

internal fun TeamDirectory.visibleAssets(actor: UUID, team: TeamRecord): Sequence<AssetSummary> {
	val all = canViewAsset(actor, team)
	val owner = OwnerRef.Team(team.id)
	return data.assets.values.asSequence().filter { it.owner == owner && (all || canViewAsset(actor, team, it.instanceId)) }
}

internal fun TeamSavedData.archiveReviewer(team: TeamRecord, actor: UUID) = archiveAllows("${team.memberKey(actor)}|review")

private fun TeamSavedData.archiveAllows(key: String) = (archiveAccess[key] ?: 0L) > now()

/** Preserve the union of the actual grants, including expirations and instance scopes, before ending membership. */
private fun TeamDirectory.retainAccess(team: TeamRecord, actor: UUID) = with(data) {
	val member = team.memberKey(actor)
	val time = now()
	fun snapshot(permission: String, key: String, scoped: Boolean = false) {
		val id = GTPM.id(permission)
		if (permitted(actor, team, id, "", Long.MAX_VALUE)) {
			archiveAccess[key] = Long.MAX_VALUE
			return
		}
		fun scope(name: String, expiresAt: Long) {
			if (name != "*" && !scoped) return
			val instance = if (name == "*") "" else name
			if (!permitted(actor, team, id, instance, time)) return
			val access = when {
				instance.isEmpty() -> key
				permission == "asset/view" -> "$key|asset|$instance"
				else -> "$key|$instance"
			}
			archiveAccess.merge(access, if (expiresAt == 0L) Long.MAX_VALUE else expiresAt, ::maxOf)
		}
		for (grant in grants.values) {
			if (grant.playerId == actor && grant.teamId == team.id && grant.permission == id && grant.isEffective(time)) scope(grant.scope, grant.expiresAt)
		}
		for (link in roleBindings.values) {
			if (link.playerId == actor && link.teamId == team.id && link.isEffective(time) && id in roles[link.role]?.permissions.orEmpty()) scope(link.scope, link.expiresAt)
		}
	}
	snapshot("asset/view", member, true)
	if (canReview(actor, team)) {
		if (member in reviewers) archiveAccess["$member|review"] = Long.MAX_VALUE else snapshot("approval/review", "$member|review")
	}
	for (action in MachineAssets.resourceActions) snapshot("machine/${action.name.lowercase(Locale.ROOT)}", "$member|${action.name}", true)
}

private fun TeamDirectory.recordAssetEvent(owner: OwnerRef, action: String, reason: String) {
	if (owner is OwnerRef.Team) {
		data.teams[owner.teamId]?.let { audit(UUID(0, 0), it.id.asString(), action, reason, it.revision) }
	}
}

private fun TeamDirectory.touchOwner(owner: OwnerRef, action: String, reason: String) {
	if (owner is OwnerRef.Team) data.teams[owner.teamId]?.let { changed(UUID(0, 0), it, action, reason) }
}

private fun TeamDirectory.clearPolicy(key: String) {
	data.assetPlans.remove(key)
	data.categories.remove(key)
	data.offers.remove(key)
	data.portRules.remove(key)
}

private fun TeamDirectory.changeAsset(row: AssetSummary, status: String, owner: OwnerRef = row.owner) {
	val next = row.copy(status = status, owner = owner, revision = row.revision + 1)
	data.assets[row.key] = next
	data.assetPlans.remove(row.key)
	if (owner != row.owner) {
		clearPolicy(row.key)
		touchOwner(owner, "asset/receive", row.instanceId)
	}
	loaded[row.key]?.refreshTeamAsset()
}

private fun TeamDirectory.selectAssets(team: TeamRecord, selector: String): List<AssetSummary> {
	val ids = selector.split(',').toSet()
	return data.assets.values.filter {
		it.owner == OwnerRef.Team(team.id) && when {
			selector == "*" -> true
			selector.startsWith("group:") -> data.categories[it.key] == selector.substringAfter(':')
			selector.startsWith("type:") -> it.provider.toString() == selector.substringAfter(':')
			else -> it.instanceId in ids
		}
	}.also { if (selector != "*" && ':' !in selector && it.size != ids.size) return emptyList() }
}

/** Resolve the whole selector before authorizing it. A mixed batch must never be partially applied. */
internal fun TeamDirectory.canViewSelection(actor: UUID, team: TeamRecord, input: String): Boolean {
	if (canViewAsset(actor, team)) return true
	val selected = selectAssets(team, input.substringBefore(' '))
	return selected.isNotEmpty() && selected.all { canViewAsset(actor, team, it.instanceId) }
}

internal fun TeamDirectory.assetVersions(team: TeamRecord, action: String, input: String): Object2ObjectOpenHashMap<String, Long> {
	val selector = if (action == "archive") "*" else input.substringBefore(' ')
	return selectAssets(team, selector).associateTo(Object2ObjectOpenHashMap()) { it.key to it.revision }
}

internal fun TeamDirectory.assetAction(actor: UUID, team: TeamRecord, action: String, input: String): TeamResult<*> {
	val id = team.id
	val archived = team.status == TeamStatus.ARCHIVED
	val leader = team.leader.orElse(null) == actor
	val args = input.trim().split(' ')
	if (action == "dispose" && (args.size != 2 || input != args.joinToString(" "))) return failure(INVALID_ARGUMENT)
	if (action == "acceptasset") {
		val row = data.assets["$machines|${args[0]}"] ?: return failure(INVALID_ARGUMENT)
		val receiver = data.offers[row.key] ?: return failure(CONFLICT)
		if (row.status !in setOf("ACTIVE", "HELD") || rule(id, GTPM.id("offer")) == Rule.DENY) return failure(ACCESS_DENIED)
		val accepts = when (receiver) {
			is OwnerRef.Team -> receiver.teamId !in isolated && data.teams[receiver.teamId]?.let { (val status, val leader) -> status == TeamStatus.ACTIVE && leader.orElse(null) == actor } == true
			is OwnerRef.Player -> receiver.playerId == actor
			else -> false
		}
		if (!accepts || row.owner != OwnerRef.Team(id)) return failure(ACCESS_DENIED)
		changeAsset(row, "ACTIVE", receiver)
		return changed(actor, team, "asset/transfer", "${row.key} -> ${receiver.asString()}")
	}
	if (action == "recover") {
		if (!archived || !leader) return failure(ACCESS_DENIED)
		if (roster.primary(actor) != null) return failure(PRIMARY_ALREADY_ASSIGNED)
		if (nameInUse(team.name, id)) return failure(NAME_ALREADY_USED)
		roster.add(MembershipRecord.active(actor, id, MembershipKind.PRIMARY, now()))
		bindings.queue(id)
		data.archiveAccess.keys.removeIf { it.startsWith("${id.asString()}|") }
		data.archivedSolo.remove(id)
		val staleJobs = data.archiveJobs.entries.filter { (job, owner) -> owner == id && job !in data.jobResults }.map { it.key }
		for (job in staleJobs) {
			data.archiveJobs.remove(job)
			data.jobPolicies.remove(job)
			data.jobProviders.remove(job)
		}
		return changed(actor, team.copy(status = TeamStatus.ACTIVE), "team/recover", team.name)
	}
	if (archived && action !in setOf("dispose", "offer")) return failure(ACCESS_DENIED)
	if (!archived && !leader) return failure(ACCESS_DENIED)
	if (action == "dispose" && rule(id, GTPM.id("dispose")) == Rule.DENY) return failure(ACCESS_DENIED)
	if (action == "archive") return archive(actor, team)
	val selected = selectAssets(team, args[0])
	if (selected.isEmpty() || selected.any { it.provider != machines }) return failure(INVALID_ARGUMENT)
	if (archived && !leader && selected.any { !canViewAsset(actor, team, it.instanceId) }) return failure(ACCESS_DENIED)
	val option = args.getOrNull(1) ?: return failure(INVALID_ARGUMENT)
	when (action) {
		"port" -> return configurePorts(actor, team, selected, args)

		"classify" -> {
			if (!validName(option)) return failure(INVALID_NAME)
			selected.forEach { data.categories[it.key] = option }
		}

		"plan" -> {
			if (option !in listOf("FREEZE", "PUBLIC", "BEFORE", "TRANSFER", "CLEAR")) return failure(INVALID_ARGUMENT)
			if (option != "CLEAR" && selected.any { it.key in data.assetPlans }) return failure(CONFLICT)
			if (option == "TRANSFER" && selected.any { it.key !in data.offers }) return failure(CONFLICT)
			selected.forEach { if (option == "CLEAR") data.assetPlans.remove(it.key) else data.assetPlans[it.key] = option }
		}

		"offer" -> {
			if (option == "cancel") {
				if (!leader || selected.any { it.key !in data.offers }) return failure(CONFLICT)
				selected.forEach {
					data.offers.remove(it.key)
					if (!archived && it.status == "HELD") changeAsset(it, "ACTIVE")
					audit(actor, id.asString(), "asset/offer_cancel", "${it.key}@${it.revision}", team.revision, "CANCELLED")
				}
			} else {
				val target = option.substringAfter(':').uuidOrNull() ?: return failure(INVALID_ARGUMENT)
				val owner = when (option.substringBefore(':')) {
					"team" -> OwnerRef.Team(TeamId.nativeTeam(target)).takeIf { it.teamId != id && it.teamId !in isolated && data.teams[it.teamId]?.status == TeamStatus.ACTIVE }
					"player" -> OwnerRef.Player(target)
					else -> null
				} ?: return failure(INVALID_ARGUMENT)
				if (selected.any { it.key in data.offers || it.status !in setOf("ACTIVE", "FROZEN", "HELD") }) return failure(CONFLICT)
				selected.forEach {
					if (it.status == "FROZEN") changeAsset(it, "HELD")
					data.offers[it.key] = owner
					audit(actor, id.asString(), "asset/offer", "${it.key}@${it.revision} -> ${owner.asString()}", team.revision, "WAITING")
				}
			}
		}

		"dispose" -> {
			if (selected.any { (val status) -> status != "FROZEN" && status != "HELD" }) return failure(CONFLICT)
			val status = when (option) {
				"restore" -> if (archived) "HELD" else "ACTIVE"
				"public" -> "PUBLIC"
				"freeze" -> "FROZEN"
				else -> return failure(INVALID_ARGUMENT)
			}
			selected.forEach {
				data.offers.remove(it.key)
				changeAsset(it, status)
			}
		}

		else -> return failure(UNKNOWN_OPERATION)
	}
	return changed(actor, team, "asset/$action", input)
}

private fun TeamDirectory.archive(actor: UUID, team: TeamRecord): TeamResult<*> = with(data) {
	val id = team.id
	val current = selectAssets(team, "*")
	if (groupLinks.values.any { (val parent, val active) -> parent == id && active }) return failure(CONFLICT)
	if (current.any { assetPlans[it.key] == "TRANSFER" && it.key !in offers }) return failure(CONFLICT)
	val rows = roster.rows(id)
	if (rows.size == 1) archivedSolo.add(id)
	for (row in rows) retainAccess(team, row.playerId)
	for (grant in grants.values) {
		if (grant.teamId == id && roster.relation(grant.playerId, id) == null) retainAccess(team, grant.playerId)
	}
	for (asset in current) {
		val plan = assetPlans[asset.key]
		if (plan != "TRANSFER") offers.remove(asset.key)
		val disposition = when {
			plan == "PUBLIC" || asset.status == "PUBLIC" -> "PUBLIC"
			plan == "TRANSFER" -> "HELD"
			else -> "FROZEN"
		}
		changeAsset(asset, disposition)
		val outcome = if (plan == "BEFORE" || plan == "TRANSFER") "WAITING" else "APPLIED"
		audit(actor, id.asString(), "archive/asset", "${asset.key}@${asset.revision} $disposition ${offers[asset.key]?.asString().orEmpty()}", team.revision, outcome)
	}
	bindings.current(id)?.let(bindings::archive)
	for (row in rows) if (roster.relation(row.playerId, id) != null) roster.end(row)
	invitations.replaceAll { _, invite ->
		if (invite.teamId == id && invite.status == InvitationStatus.PENDING) invite.withStatus(InvitationStatus.REVOKED) else invite
	}
	groupLinks.values.removeIf { (val child, val parent) -> child == id || parent == id }
	allianceMembers.values.filter { it.teamId == id }.forEach { relations(actor, teams.getValue(id), "exit", it.alliance.toString()) }
	grants.values.removeIf { it.teamId == id }
	changed(actor, teams.getValue(id).copy(status = TeamStatus.ARCHIVED), "team/archive", "assets=${current.size}").also {
		archiveConsumers(id)
	}
}
