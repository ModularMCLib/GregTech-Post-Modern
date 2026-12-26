package com.modularmc.gtpm.api.team

import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.common.team.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.util.Optional
import java.util.UUID

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ResearchSharing {
	@Trans(source = "Share with members", translations = [Translation(ZH_CN, "在队共享")])
	MEMBERS,

	@Trans(source = "Permanent for participants", translations = [Translation(ZH_CN, "参与者永久授予")])
	PARTICIPANTS,

	@Trans(source = "By position", translations = [Translation(ZH_CN, "按岗位授权")])
	POSITION,

	@Trans(source = "By project", translations = [Translation(ZH_CN, "按项目授权")])
	PROJECT,
}

@TransPrefix(namePrefix = TEAM_VALUE)
enum class ArchivePolicy {
	@Trans(source = "Finish current step", translations = [Translation(ZH_CN, "完成本步骤")])
	CONTINUE_CURRENT,

	@Trans(source = "Finish work in progress", translations = [Translation(ZH_CN, "完成在途任务")])
	CONTINUE_IN_FLIGHT,

	@Trans(source = "Pause", translations = [Translation(ZH_CN, "暂停")])
	PAUSE,

	@Trans(source = "Cancel and settle", translations = [Translation(ZH_CN, "取消并结算")])
	CANCEL_AND_SETTLE,
}
enum class DataScope { TEAM, PLAYER, MEMBER, RELATION }

/** Typed fields belong to the registering mod. The factory must create a fresh, independent sync root. */
data class TeamDataKey<T : ISyncManaged>(val id: ResourceLocation, val scope: DataScope, val read: ResourceLocation, val write: ResourceLocation, val factory: () -> T)

data class TeamSubject(val team: TeamId, val player: UUID? = null, val relation: UUID? = null)
data class TeamPage(val permission: ResourceLocation, val rows: (TeamId, UUID) -> List<Component>)
data class BusinessRequest(val id: UUID, val team: TeamId, val actor: UUID, val revision: Long, val payload: String)
data class TeamOperation(val permission: ResourceLocation, val execute: (BusinessRequest) -> TeamResult<String>)
data class ArchiveConsumer(val policy: ArchivePolicy, val apply: (TeamId, UUID, ArchivePolicy) -> TeamResult<String>)
data class AssetProvider(val permission: ResourceLocation, val list: (TeamId, UUID) -> List<AssetSummary>)

/** Register during common setup. Callbacks run on the server thread and must deduplicate writes by request ID. */
object TeamExtensions {
	internal val permissions = Object2ObjectOpenHashMap<ResourceLocation, Component>()
	internal val fields = Object2ObjectOpenHashMap<ResourceLocation, TeamDataKey<*>>()
	internal val pages = Object2ObjectOpenHashMap<ResourceLocation, TeamPage>()
	internal val operations = Object2ObjectOpenHashMap<ResourceLocation, TeamOperation>()
	internal val consumers = Object2ObjectOpenHashMap<ResourceLocation, ArchiveConsumer>()
	internal val assets = Object2ObjectOpenHashMap<ResourceLocation, AssetProvider>()
	internal val listeners = Object2ObjectOpenHashMap<ResourceLocation, (AuditRecord) -> Unit>()

	private fun <T : Any> MutableMap<ResourceLocation, T>.registerKey(id: ResourceLocation, value: T) {
		require(putIfAbsent(id, value) == null) { "Duplicate team registration: $id" }
	}

	fun permission(id: ResourceLocation, label: Component) = apply { permissions.registerKey(id, label.copy()) }
	fun data(key: TeamDataKey<*>) = apply { fields.registerKey(key.id, key) }
	fun page(id: ResourceLocation, page: TeamPage) = apply { pages.registerKey(id, page) }
	fun operation(id: ResourceLocation, operation: TeamOperation) = apply { operations.registerKey(id, operation) }
	fun archive(id: ResourceLocation, consumer: ArchiveConsumer) = apply { consumers.registerKey(id, consumer) }
	fun assets(id: ResourceLocation, provider: AssetProvider) = apply { assets.registerKey(id, provider) }
	fun observe(id: ResourceLocation, listener: (AuditRecord) -> Unit) = apply { listeners.registerKey(id, listener) }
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
		if (directory.roster.active(actor, it.id) != null) it else it.copy(leader = Optional.empty(), creator = Optional.empty())
	}
	fun can(actor: UUID, team: TeamId, permission: ResourceLocation, scope: String = ""): Boolean {
		val record = directory.data.teams[team] ?: return false
		return directory.permitted(actor, record, permission, scope)
	}

	fun execute(player: ServerPlayer, team: TeamId, revision: Long, action: String, arguments: String, requestId: UUID): TeamResult<*> {
		if (player.server !== server) return failure(TeamErrorCode.ACCESS_DENIED)
		return directory.act(server, player.uuid, team, revision, action, arguments, requestId)
	}

	fun select(player: ServerPlayer, owner: OwnerRef, revision: Long) = if (player.server === server) directory.select(player.uuid, owner, revision) else failure(TeamErrorCode.ACCESS_DENIED)

	fun researchSubjects(player: UUID): Set<OwnerRef> = directory.readableResearch(player)

	/** Only call after the consumer has verified participation and committed the actual research result. */
	fun completeResearch(team: TeamId, requestId: UUID, participants: Set<UUID>, result: ResourceLocation) = directory.completeResearch(team, requestId, participants, result)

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
