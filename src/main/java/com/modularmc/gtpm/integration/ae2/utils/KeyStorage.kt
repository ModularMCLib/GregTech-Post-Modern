package com.modularmc.gtpm.integration.ae2.utils

import com.modularmc.gtpm.api.sync_system.SyncDataHolder
import com.modularmc.gtpm.api.sync_system.TrackedObject2LongMap
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged

import com.modularmc.mmclutils.utils.MathUtils

import appeng.api.config.Actionable
import appeng.api.networking.security.IActionSource
import appeng.api.stacks.AEKey
import appeng.api.storage.MEStorage
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Ordered ME contents shared directly by the machine and its UI.  */
open class KeyStorage :
	Iterable<Object2LongMap.Entry<AEKey>>,
	ISyncManaged {
	@JvmField
	@SaveField
	@SyncToClient
	val storage: Object2LongMap<AEKey> = TrackedObject2LongMap()

	private val syncDataHolder = SyncDataHolder(this)

	var entries: ObjectList<Entry> = ObjectList.of()
		private set

	private var onContentsChanged = Runnable {}

	fun setOnContentsChanged(listener: Runnable) {
		onContentsChanged = listener
	}

	override fun getSyncDataHolder(): SyncDataHolder = syncDataHolder

	override fun getParentSyncObject(): ISyncManaged? = null

	fun insertInventory(inventory: MEStorage, source: IActionSource) {
		var changed = false
		val iterator = iterator()
		while (iterator.hasNext()) {
			val entry = iterator.next()
			val amount = entry.getLongValue()
			val inserted = inventory.insert(entry.key, amount, Actionable.MODULATE, source)
			if (inserted > 0) {
				if (inserted >= amount) {
					iterator.remove()
				} else {
					entry.setValue(amount - inserted)
				}
				changed = true
			}
		}
		if (changed) onChanged()
	}

	/**
	 * Settles a positive recipe output on this buffer. Only the excess of this key is discarded.
	 * Returns the discarded amount so delivery never retries it on another bus.
	 */
	fun addOutput(key: AEKey, amount: Long): Long {
		require(amount > 0) { "Output amount must be positive" }
		val before = storage.getLong(key)
		val after = MathUtils.saturatedAddNonNegative(before, amount)
		if (after != before) put(key, after)
		return amount - (after - before)
	}

	fun put(key: AEKey, amount: Long): Boolean {
		if (storage.put(key, amount) == amount) return false
		onChanged()
		return true
	}

	fun remove(key: AEKey): Boolean {
		if (storage.removeLong(key) == 0L) return false
		onChanged()
		return true
	}

	fun onChanged() {
		onContentsChanged.run()
	}

	@ClientFieldChangeListener(fieldName = ["storage"])
	private fun updateEntries() {
		val contents = ObjectArrayList<Entry>(storage.size)
		for (entry in storage.object2LongEntrySet()) contents.add(Entry(entry.key, entry.getLongValue()))
		entries = contents
	}

	override fun iterator(): MutableIterator<Object2LongMap.Entry<AEKey>> = storage.object2LongEntrySet().iterator()

	val isEmpty: Boolean
		get() = storage.isEmpty()

	@JvmRecord
	data class Entry(val key: AEKey, val amount: Long)
}
