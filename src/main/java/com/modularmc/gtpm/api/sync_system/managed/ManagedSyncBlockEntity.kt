package com.modularmc.gtpm.api.sync_system.managed

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.sync_system.ClassSyncData
import com.modularmc.gtpm.common.network.MachineObservers
import com.modularmc.gtpm.common.network.MachineSyncBatch
import com.modularmc.gtpm.common.network.packets.CPacketMachineSyncToServer

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.Connection
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientGamePacketListener
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk
import net.neoforged.neoforge.network.PacketDistributor

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import org.jetbrains.annotations.MustBeInvokedByOverriders
import org.jetbrains.annotations.Nullable

/**
 * A BlockEntity that manages sync and save data via the `ISyncManaged` syncdata system.
 *
 * @see ISyncManaged
 */
abstract class ManagedSyncBlockEntity :
	BlockEntity,
	ISyncManaged {
	private var dirty = false
	private var lastSaveRequest = Long.MIN_VALUE
	private var storedContents: Any? = null
	private var pendingSave: Pair<ByteArray, ObjectArrayList<Any?>>? = null
	private var loadingFields = false

	constructor(info: BlockEntityCreationInfo) : super(info.type(), info.pos(), info.state())

	constructor(type: BlockEntityType<*>, pos: BlockPos, blockState: BlockState) : super(type, pos, blockState)

	fun isDirty(): Boolean = dirty

	fun setDirty(dirty: Boolean) {
		this.dirty = dirty
	}

	/**
	 * Saves BE data to world save.
	 */
	final override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
		lastSaveRequest = Long.MIN_VALUE
		super.saveAdditional(tag, registries)
		val storage = getSyncDataHolder()
		val values = storage.savedValues()
		storage.saveFields(tag, registries)
		pendingSave = values?.let { tag.getByteArray(SAVED_FIELDS) to it }
	}

	/**
	 * Loads the machine fields after the block entity has read its own data.
	 */
	@MustBeInvokedByOverriders
	override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
		super.loadAdditional(tag, registries)
		loadingFields = true
		try {
			val storage = getSyncDataHolder()
			storage.loadFields(tag, registries)
			storedContents = storage.savedValues() ?: tag.getByteArray(SAVED_FIELDS)
			pendingSave = null
		} finally {
			loadingFields = false
		}
	}

	/** Only accept values captured with this chunk's actual bytes. Other callers may copy a BE at any time. */
	fun rememberStoredContents(tag: CompoundTag) {
		val bytes = tag.getByteArray(SAVED_FIELDS)
		storedContents = pendingSave?.takeIf { it.first === bytes }?.second ?: bytes
		pendingSave = null
	}

	private fun storedContentsChanged(registries: HolderLookup.Provider): Boolean {
		val previous = storedContents ?: return true
		if (previous !is ByteArray) return previous != getSyncDataHolder().savedValues()
		val data = getSyncDataHolder().serializeToSaveFieldData(registries)
		return if (data.isEmpty()) previous.isNotEmpty() else !previous.contentEquals(data.toBytes())
	}

	companion object {
		/** Check escaping references at world-save and unload boundaries only, independently of viewers. */
		@JvmStatic
		fun checkStoredContents(chunk: LevelChunk) {
			if (chunk.isUnsaved) return
			val level = chunk.level as? ServerLevel ?: return
			for (entity in chunk.blockEntities.values) {
				if (entity is ManagedSyncBlockEntity && entity.storedContentsChanged(level.registryAccess())) {
					chunk.isUnsaved = true
					return
				}
			}
		}
	}

	final override fun handleUpdateTag(tag: CompoundTag, registries: HolderLookup.Provider) {}

	final override fun onDataPacket(net: Connection, pkt: ClientboundBlockEntityDataPacket, registries: HolderLookup.Provider) {}

	/**
	 * Called to gather BE data to be sent when a client loads this BE.
	 */
	override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag = CompoundTag()

	/**
	 * Called to get an update packet which is sent to clients to notify them when a loaded BE's data changes.
	 */
	@Nullable
	override fun getUpdatePacket(): Packet<ClientGamePacketListener>? = null

	@Nullable
	override fun getParentSyncObject(): ISyncManaged? = null

	override fun setLevel(level: Level) {
		super.setLevel(level)
		if (level !is ServerLevel) return
		for (field in ClassSyncData.getClassData(javaClass).storages) {
			val storage = field.handle.get(this) as ManagedStorage? ?: continue
			val sync = field.hasSyncToClient || field.hasSyncBoth
			storage.setChangeListener { onFieldWrite(sync, true) }
		}
	}

	final override fun onFieldWrite(sync: Boolean, persist: Boolean) {
		val world = level as? ServerLevel ?: return
		if (isRemoved || loadingFields) return
		if (sync) getSyncDataHolder().requested = true
		if (persist) requestSave(world)
	}

	final override fun markAsChanged() {
		if (loadingFields) return
		dirty = true
		onFieldWrite(sync = true, persist = true)
	}

	// Explicit vanilla calls also notify surrounding blocks, even after another write in this tick.
	override fun setChanged() {
		if (loadingFields) return
		val world = level ?: return
		if (world is ServerLevel) requestSave(world) else world.blockEntityChanged(blockPos)
		if (!blockState.isAir) world.updateNeighbourForOutputSignal(blockPos, blockState.block)
	}

	private fun requestSave(serverLevel: ServerLevel) {
		val tick = serverLevel.gameTime
		if (lastSaveRequest == tick) return
		val chunk = serverLevel.chunkSource.getChunkNow(blockPos.x shr 4, blockPos.z shr 4) ?: return
		chunk.isUnsaved = true
		storedContents = null
		lastSaveRequest = tick
	}

	override fun setRemoved() {
		getSyncDataHolder().resyncAllFields()
		super.setRemoved()
	}

	@MustBeInvokedByOverriders
	open fun serverTick() {
		val serverLevel = level as? ServerLevel ?: return
		val storage = getSyncDataHolder()
		val viewers = MachineObservers.viewers(serverLevel, this)
		if (viewers.isEmpty()) {
			storage.pauseClientUpdates()
			dirty = false
			return
		}
		// Compare simple values directly. Only inspect escaped mutable contents periodically.
		val inspect = (serverLevel.gameTime + blockPos.hashCode()) % 20L == 0L
		val full = storage.isFullSyncPending()
		val changes = storage.pollClientChanges(serverLevel.registryAccess(), inspect)
		if (!changes.isEmpty()) {
			for (index in viewers.indices) MachineSyncBatch.enqueue(viewers[index], this, changes, full)
			dirty = true
		}
		if (dirty) {
			serverLevel.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
			dirty = false
		}
	}

	open fun clientTick() {}

	open fun sendServerSyncChanges() {
		if (level == null || !level!!.isClientSide) {
			return
		}

		val registryAccess = level!!.registryAccess()
		val rootChanges = getSyncDataHolder().collectServerNetworkChanges(registryAccess)
		if (!rootChanges.isEmpty()) {
			PacketDistributor.sendToServer(CPacketMachineSyncToServer(blockPos, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)!!, rootChanges))
		}

		if (this is MetaMachine) {
			for (trait in syncTraits) {
				val traitChanges = trait.getSyncDataHolder().collectServerNetworkChanges(registryAccess)
				if (!traitChanges.isEmpty()) {
					PacketDistributor.sendToServer(CPacketMachineSyncToServer.forMachineTrait(this, trait, traitChanges))
				}
			}
		}
	}
}
