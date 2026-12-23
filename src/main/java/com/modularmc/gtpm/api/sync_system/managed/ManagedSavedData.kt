package com.modularmc.gtpm.api.sync_system.managed

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.SyncDataHolder
import com.modularmc.gtpm.api.sync_system.SyncFieldData

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.Tag
import net.minecraft.world.level.saveddata.SavedData

internal val SAVED_FIELDS = "${GTPM.MOD_ID}_sync_data"

// Vanilla owns the outer tag. Nested field values use the same byte format as SyncFieldData.
internal fun SyncDataHolder.saveFields(tag: CompoundTag, registries: HolderLookup.Provider) {
	val fields = serializeToSaveFieldData(registries)
	if (!fields.isEmpty()) tag.putByteArray(SAVED_FIELDS, fields.toBytes())
}

internal fun SyncDataHolder.loadFields(tag: CompoundTag, registries: HolderLookup.Provider) {
	if (tag.contains(SAVED_FIELDS, Tag.TAG_BYTE_ARRAY.toInt())) {
		deserializeFieldData(registries, SyncFieldData.fromBytes(tag.getByteArray(SAVED_FIELDS)), false)
	}
}

/**
 * A [SavedData] object that stores and loads its data via the sync system.<br></br>
 * [ManagedSavedData] is not synced to clients.
 */
abstract class ManagedSavedData :
	SavedData(),
	ISyncManaged {
	private val syncDataHolder = SyncDataHolder(this)

	protected fun loadFields(tag: CompoundTag, registries: HolderLookup.Provider) {
		syncDataHolder.loadFields(tag, registries)
	}

	override fun getSyncDataHolder(): SyncDataHolder = syncDataHolder

	override fun getParentSyncObject(): ISyncManaged? = null

	override fun isDirty(): Boolean = true

	override fun save(compoundTag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
		syncDataHolder.saveFields(compoundTag, registries)
		return compoundTag
	}
}
