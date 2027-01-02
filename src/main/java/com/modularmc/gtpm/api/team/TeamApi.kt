package com.modularmc.gtpm.api.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.common.team.*

import com.modularmc.registrate.localization.annotation.EnumEnUS
import com.modularmc.registrate.localization.annotation.EnumZhCN
import com.modularmc.registrate.localization.annotation.TransPrefix

import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ResearchSharing {
	@EnumEnUS("Share with members")
	@EnumZhCN("在队共享")
	MEMBERS,

	@EnumEnUS("Permanent for participants")
	@EnumZhCN("参与者永久授予")
	PARTICIPANTS,

	@EnumEnUS("By position")
	@EnumZhCN("按岗位授权")
	POSITION,

	@EnumEnUS("By project")
	@EnumZhCN("按项目授权")
	PROJECT,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ArchivePolicy {
	@EnumEnUS("Finish current step")
	@EnumZhCN("完成本步骤")
	CONTINUE_CURRENT,

	@EnumEnUS("Finish work in progress")
	@EnumZhCN("完成在途任务")
	CONTINUE_IN_FLIGHT,

	@EnumEnUS("Pause")
	@EnumZhCN("暂停")
	PAUSE,

	@EnumEnUS("Cancel and settle")
	@EnumZhCN("取消并结算")
	CANCEL_AND_SETTLE,
}

enum class DataScope { TEAM, PLAYER, MEMBER, RELATION }

/** Typed fields belong to the registering mod. The factory must create a fresh, independent sync root. */
data class TeamDataKey<T : ISyncManaged>(val id: Identifier, val scope: DataScope, val read: Identifier, val write: Identifier, val factory: () -> T)

data class TeamSubject(val team: TeamId, val player: UUID? = null, val relation: UUID? = null)
data class TeamPage(val permission: Identifier, val rows: (TeamId, UUID) -> List<Component>)
data class BusinessRequest(val id: UUID, val team: TeamId, val actor: UUID, val revision: Long, val payload: String)
data class TeamOperation(val permission: Identifier, val execute: (BusinessRequest) -> TeamResult<String>)
data class ArchiveConsumer(val policy: ArchivePolicy, val apply: (TeamId, UUID, ArchivePolicy) -> TeamResult<String>)
data class AssetProvider(val permission: Identifier, val list: (TeamId, UUID) -> List<AssetSummary>)

/** Register during common setup. Callbacks run on the server thread and must deduplicate writes by request ID. */
object TeamExtensions {
	internal val questContribution = GTPM.id("quest/contribute")
	internal val permissions: MutableMap<Identifier, Component> = ConcurrentHashMap()
	internal val fields: MutableMap<Identifier, TeamDataKey<*>> = ConcurrentHashMap()
	internal val pages: MutableMap<Identifier, TeamPage> = ConcurrentHashMap()
	internal val operations: MutableMap<Identifier, TeamOperation> = ConcurrentHashMap()
	internal val consumers: MutableMap<Identifier, ArchiveConsumer> = ConcurrentHashMap()
	internal val assets: MutableMap<Identifier, AssetProvider> = ConcurrentHashMap()
	internal val listeners: MutableMap<Identifier, (AuditRecord) -> Unit> = ConcurrentHashMap()

	init {
		permission(questContribution, TeamText.QUEST_CONTRIBUTE())
	}

	private fun <T : Any> MutableMap<Identifier, T>.registerKey(id: Identifier, value: T) {
		require(putIfAbsent(id, value) == null) { "Duplicate team registration: $id" }
	}

	fun permission(id: Identifier, label: Component) = apply { permissions.registerKey(id, label.copy()) }
	fun data(key: TeamDataKey<*>) = apply { fields.registerKey(key.id, key) }
	fun page(id: Identifier, page: TeamPage) = apply { pages.registerKey(id, page) }
	fun operation(id: Identifier, operation: TeamOperation) = apply { operations.registerKey(id, operation) }
	fun archive(id: Identifier, consumer: ArchiveConsumer) = apply { consumers.registerKey(id, consumer) }
	fun assets(id: Identifier, provider: AssetProvider) = apply { assets.registerKey(id, provider) }
	fun observe(id: Identifier, listener: (AuditRecord) -> Unit) = apply { listeners.registerKey(id, listener) }
}

/** One logical server. Call on its main thread. Query results are detached from authoritative collections. */
class TeamApi private constructor(private val server: MinecraftServer) {
	private val directory: TeamDirectory
		get() {
			check(server.isSameThread) { "Team access outside the server thread" }
			return TeamDirectory.get(server)
		}

	fun player(actor: UUID) = directory.snapshot(actor)
	fun visibleTo(actor: UUID) = directory.data.teams.values.filter { directory.visible(actor, it) }.map {
		if (directory.roster.active(actor, it.id) != null || it.leader.orElse(null) == actor) {
			it
		} else {
			it.copy(leader = Optional.empty(), creator = Optional.empty())
		}
	}
	fun can(actor: UUID, team: TeamId, permission: Identifier, scope: String = ""): Boolean {
		val record = directory.data.teams[team] ?: return false
		return directory.permitted(actor, record, permission, scope)
	}

	fun execute(player: ServerPlayer, team: TeamId, revision: Long, action: String, arguments: String, requestId: UUID): TeamResult<*> {
		if (player.level().server !== server) return failure(TeamErrorCode.ACCESS_DENIED)
		return directory.act(server, player.uuid, team, revision, action, arguments, requestId)
	}

	fun select(player: ServerPlayer, owner: OwnerRef, revision: Long) = if (player.level().server === server) directory.select(player.uuid, owner, revision) else failure(TeamErrorCode.ACCESS_DENIED)

	fun researchSubjects(player: UUID): Set<OwnerRef> = directory.readableResearch(player)

	/** Only call after the consumer has verified participation and committed the actual research result. */
	fun completeResearch(team: TeamId, requestId: UUID, participants: Set<UUID>, result: Identifier) = directory.completeResearch(team, requestId, participants, result)

	fun <T : ISyncManaged> read(actor: UUID, subject: TeamSubject, key: TeamDataKey<T>): TeamResult<T> {
		val team = directory.data.teams[subject.team] ?: return failure(TeamErrorCode.TEAM_NOT_FOUND)
		val path = path(actor, subject, key) ?: return failure(TeamErrorCode.ACCESS_DENIED)
		if (!can(actor, team.id, key.read)) return failure(TeamErrorCode.ACCESS_DENIED)
		val value = key.factory()
		directory.data.extensionFields[path]?.let {
			value.getSyncDataHolder().deserializeFieldData(server.registryAccess(), SyncFieldData.fromBytes(it.copyOf()), false)
		}
		return TeamResult.Success(value, team.revision)
	}

	fun <T : ISyncManaged> write(actor: UUID, subject: TeamSubject, key: TeamDataKey<T>, value: T?, expectedRevision: Long): TeamResult<*> {
		val team = directory.data.teams[subject.team] ?: return failure(TeamErrorCode.TEAM_NOT_FOUND)
		val path = path(actor, subject, key) ?: return failure(TeamErrorCode.ACCESS_DENIED)
		if (!can(actor, team.id, key.write)) return failure(TeamErrorCode.ACCESS_DENIED)
		if (team.revision != expectedRevision) return failure(TeamErrorCode.STALE_REVISION)
		if (value == null) {
			directory.data.extensionFields.remove(path)
		} else {
			directory.data.extensionFields[path] = value.getSyncDataHolder().serializeToSaveFieldData(server.registryAccess()).toBytes()
		}
		return directory.changed(actor, team, "data/write", key.id.toString())
	}

	private fun path(actor: UUID, subject: TeamSubject, key: TeamDataKey<*>): String? {
		if (TeamExtensions.fields[key.id] !== key) return null
		val target = when (key.scope) {
			DataScope.TEAM -> subject.team.asString()

			DataScope.PLAYER -> if (subject.player == actor) actor.toString() else return null

			DataScope.MEMBER -> directory.roster.active(subject.player ?: return null, subject.team)?.id?.toString() ?: return null

			DataScope.RELATION -> directory.data.groupLinks[subject.relation ?: return null]?.takeIf {
				it.active && (it.parent == subject.team || it.child == subject.team)
			}?.id?.toString() ?: return null
		}
		return "${key.id}|${key.scope}|$target"
	}

	companion object {
		@JvmStatic fun get(server: MinecraftServer) = TeamApi(server)
	}
}
