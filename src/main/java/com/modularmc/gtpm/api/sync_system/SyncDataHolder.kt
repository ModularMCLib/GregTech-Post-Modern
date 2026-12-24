package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.managed.ManagedStorage
import com.modularmc.gtpm.api.sync_system.serialization.CollectionCodecs
import com.modularmc.gtpm.api.sync_system.serialization.CollectionDelta
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork

import net.minecraft.core.HolderLookup
import net.minecraft.core.RegistryAccess

import com.mojang.serialization.Dynamic
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet
import org.jetbrains.annotations.Nullable

import java.lang.invoke.MethodHandle
import java.lang.invoke.WrongMethodTypeException
import java.util.BitSet

/**
 * Result of validating and transactionally applying one client-to-server field update batch.
 */
data class ServerFieldUpdateResult(val accepted: Boolean, val changed: Boolean, @field:Nullable val rejectionReason: String?) {
	companion object {
		@JvmStatic
		fun accepted(changed: Boolean): ServerFieldUpdateResult = ServerFieldUpdateResult(true, changed, null)

		@JvmStatic
		fun rejected(reason: String): ServerFieldUpdateResult = ServerFieldUpdateResult(false, false, reason)
	}
}

/**
 * Class that holds all sync info for an [ISyncManaged] object.
 */
class SyncDataHolder(private val holder: ISyncManaged) {
	private val syncData: ClassSyncData = ClassSyncData.getClassData(holder.javaClass)
	private val clientFields = syncData.getOrderedClientSyncFields()
	private val cachedClientValues = Array<Any?>(clientFields.size) { clientFields[it].bind(holder, syncData.getManagedFields()) }
	private val cachedClientData = arrayOfNulls<Any>(clientFields.size)
	private val cachedServerData = arrayOfNulls<Any>(syncData.getOrderedServerUpdateFields().size)
	private var dirtySyncFields: BitSet? = null
	private var authoritativeClientFields: BitSet? = null
	private val rpcChildren: MutableList<ISyncManaged?> = ObjectArrayList()

	/** Returns the same ordered managed receivers used by LDLib2's root storage RPC lookup. */
	fun getManaged(): List<ISyncManaged> {
		val result = ObjectArrayList<ISyncManaged>()
		val seen = ReferenceOpenHashSet<ISyncManaged>()
		fun collect(value: ISyncManaged) {
			if (!seen.add(value)) return
			result.add(value)
			val storage = value.getSyncDataHolder()
			for (child in storage.rpcChildren) if (child != null) collect(child)
			for (field in storage.syncData.getManagedFields()) {
				val child = field.read(value)
				if (child is ISyncManaged) collect(child)
			}
		}
		collect(holder)
		return result
	}

	/** Attaches a child in the same construction order on both sides. Call on the owning game thread. */
	fun attachRPC(child: ISyncManaged) {
		rpcChildren.add(child)
	}

	/** Detaches an object without changing the addresses of the remaining children. */
	fun detachRPC(child: ISyncManaged) {
		val index = rpcChildren.indexOfFirst { it === child }
		if (index >= 0) rpcChildren[index] = null
	}

	@field:Nullable
	private var pendingClientChanges: SyncFieldData? = null
	internal var requested = false
	private var resyncAll = true
	private var hasClientBaseline = false
	private var comparison: SyncChanges? = null

	/**
	 * Instructs the sync system that this field has been updated and must be synced with clients.
	 *
	 * @param fieldName The field that has changed.
	 */
	fun markClientSyncFieldDirty(fieldName: String) {
		for (index in clientFields.indices) {
			if (clientFields[index].fieldName == fieldName) markDirty(index)
		}
		holder.markAsChanged()
	}

	private fun markDirty(index: Int) {
		val dirty = dirtySyncFields ?: BitSet(clientFields.size).also { dirtySyncFields = it }
		dirty.set(index)
	}

	fun resyncAllFields() {
		comparison = null
		resyncAll = true
		holder.onFieldWrite(sync = true, persist = false)
	}

	/**
	 * Returns whether the next changed-only scan is the holder's initial authoritative sync.
	 * The value is read before scanning because the scan consumes the resync marker.
	 */
	fun isFullSyncPending(): Boolean = resyncAll || comparison?.failed == true

	fun serializeToItemFieldData(registries: HolderLookup.Provider): SyncFieldData {
		val builder = SyncFieldData.builder()
		for (field in syncData.getItemSaveFields()) {
			val value = FieldSyncHandler.serializeFieldData(
				registries,
				holder,
				field,
				writeClientFields = false,
				fullSync = false,
			)
			if (value != null) {
				builder.put(field.componentKey, value)
			}
		}
		return builder.build()
	}

	/** Reads menu data without consuming changes waiting for world tracking clients. */
	fun getClientData(registries: HolderLookup.Provider): SyncFieldData = capture(registries, full = true, readOnly = true).networkData()

	fun serializeFullClientSyncData(registries: HolderLookup.Provider): SyncFieldData = capture(registries, full = true).networkData()

	/**
	 * Serializes one client field for validation without consuming pending changes or updating synchronization caches.
	 */
	fun serializeClientField(registries: HolderLookup.Provider, fieldName: String): Dynamic<*>? {
		val field = clientFields.singleOrNull { candidate -> candidate.fieldName == fieldName }
			?: throw IllegalArgumentException("Unknown or ambiguous client sync field: $fieldName")
		return FieldSyncHandler.serializeFieldData(
			registries,
			holder,
			field,
			writeClientFields = true,
			fullSync = true,
		)
	}

	fun serializeToFieldData(registries: HolderLookup.Provider, writeClientFields: Boolean, fullSync: Boolean): SyncFieldData = if (writeClientFields) {
		if (fullSync) {
			serializeFullClientSyncData(registries)
		} else {
			if (pendingClientChanges == null) {
				scanAndMarkChanges(registries)
			}
			getPendingChanges()
		}
	} else {
		serializeToSaveFieldData(registries)
	}

	/** Fall back to the actual serialized bytes if any field lacks an immutable comparison value. */
	internal fun savedValues(): ObjectArrayList<Any?>? {
		val values = ObjectArrayList<Any?>(syncData.savedFields.size + 1)
		values.add(holder.javaClass)
		for (field in syncData.savedFields) {
			val value = field.read(holder)

			val codec = field.contextual
			values.add(
				when {
					value == null -> null
					codec != null -> codec.savedValue(value) ?: return null
					field.scalar -> value
					else -> return null
				},
			)
		}
		return values
	}

	fun serializeToSaveFieldData(registries: HolderLookup.Provider): SyncFieldData {
		val builder = SyncFieldData.builder()
		for (field in syncData.savedFields) {
			val value = FieldSyncHandler.serializeFieldData(
				registries,
				holder,
				field,
				writeClientFields = false,
				fullSync = false,
			)
			if (value != null) {
				builder.put(field.componentKey, value)
			}
		}
		return builder.build()
	}

	fun scanAndMarkChanges(registries: HolderLookup.Provider): Boolean {
		val changes = capture(registries, resyncAll) ?: return false
		val data = changes.encode()
		if (data.isEmpty()) return false
		pendingClientChanges = data
		return true
	}

	/** Full packets preserve ordering with menu/chunk opens. Subsequent scans have at most one batch in flight. */
	fun pollClientChanges(registries: RegistryAccess): SyncFieldData = pollClientChanges(registries, inspectContents = true)

	/** Detached work may finish on its own, but must never overwrite the next observer's full data. */
	internal fun pauseClientUpdates() {
		if (hasClientBaseline) {
			for (i in clientFields.indices) {
				val value = cachedClientValues[i] ?: continue
				if (value === EmptyContainer) continue
				when (value) {
					is TrackedCollection -> value.writes.pause()
					is ISyncManaged -> value.getSyncDataHolder().pauseClientUpdates()
					else -> clientFields[i].contextual?.indexedChildren(value)?.forEach { it?.getSyncDataHolder()?.pauseClientUpdates() }
				}
			}
		}
		hasClientBaseline = false
		requested = false
		comparison = null
		pendingClientChanges = null
		resyncAll = true
	}

	internal fun pollClientChanges(registries: RegistryAccess, inspectContents: Boolean): SyncFieldData {
		if (isFullSyncPending()) return serializeFullClientSyncData(registries)
		val pending = comparison
		val ready = if (pending == null) SyncFieldData.EMPTY else pending.result ?: return SyncFieldData.EMPTY
		comparison = capture(registries, full = false, reuse = pending, inspectContents = inspectContents)
		comparison?.submit()
		return ready
	}

	private fun capture(registries: HolderLookup.Provider, full: Boolean, readOnly: Boolean = false, reuse: SyncChanges? = null, inspectContents: Boolean = true): SyncChanges? {
		val inspect = inspectContents || requested
		if (!readOnly) requested = false
		var changes: SyncChanges? = null
		val dirty = dirtySyncFields
		for (index in clientFields.indices) {
			val field = clientFields[index]
			val last = cachedClientValues[index]
			val value = if (full && last == null) field.bind(holder, syncData.getManagedFields()) else field.read(holder)
			val force = full || dirty?.get(index) == true
			val contextual = field.contextual
			val container = field.container
			val tracking = field.tracking
			if (tracking != null && value !== last && !readOnly && last is TrackedCollection) last.writes.pause()
			if (tracking != null && value is TrackedCollection) {
				val writes = value.writes
				val replace = force || value !== last
				if (!replace && !writes.changed) continue
				val current = tracking.capture(value, replace, field.canDetach, registries)
				if (current != null) {
					val batch = changes ?: (reuse ?: SyncChanges()).also { changes = it }
					batch.add(field.componentKey, null, current, if (field.canDetach) tracking else null, true)
				}
				if (readOnly) {
					if (hasClientBaseline && (value !== last || writes.changed)) markDirty(index)
				} else {
					writes.begin(value.size)
					cachedClientValues[index] = value
					cachedClientData[index] = null
					if (full && field.hasSyncBoth) cachedServerData[syncData.serverIndex[index]] = CollectionWrites.Revision(writes)
				}
				continue
			}
			if (!force && tracking != null && value != null) {
				// Stable references can still change in place. Compare the last detached contents before
				// allocating another snapshot, even between periodic inspections of mutable elements.
				if (SyncChanges.equalValues(cachedClientData[index], value)) continue
			} else if (!force) {
				if (value === last && (value == null || field.scalar || (!inspect && (container || contextual == null)) || contextual?.isImmutable() == true)) continue
				if (field.canDetach && !container && value == last) continue
				if (!inspect && last === EmptyContainer && value != null) continue
			}

			val managed = contextual === ISyncManaged.CODEC
			val empty = when {
				value is Collection<*> -> value.isEmpty()
				value is Map<*, *> -> value.isEmpty()
				(force || inspect) && value is ManagedStorage -> value.isEmpty
				else -> false
			}
			if (!force && empty && last === EmptyContainer) continue

			val codec = if (field.canDetach) FieldSyncHandler.ordinaryNetwork(field) else null
			val elements = field.stream as? CollectionDelta
			var captured: Any? = null
			val current: Any?
			var required = force || value == null
			val children = if (!managed && value != null && contextual != null && !container) contextual.indexedChildren(value) else null
			when {
				value == null -> current = null

				codec != null -> current = SyncChanges.detach(value)

				elements != null -> {
					// Registry-dependent elements are compared and encoded before leaving the owner thread.
					val previous = cachedClientData[index]
					current = if (force || previous == null) {
						FieldNetwork.encode(elements, value, registries)
					} else {
						elements.changes(previous, value, registries) ?: continue
					}
					captured = SyncChanges.detach(value)
					required = true
				}

				managed && value is ISyncManaged -> {
					val child = value.getSyncDataHolder()
					required = force || value !== last || child.isFullSyncPending()
					current = child.capture(registries, required, readOnly, inspectContents = inspectContents) ?: if (required) SyncChanges() else continue
				}

				children != null -> {
					required = force || value !== last
					current = captureChildren(children, registries, required, readOnly, inspectContents) ?: if (required) SyncChanges() else continue
				}

				else -> {
					val owned = contextual != null && !container && (contextual.tracksChanges() || value is ISyncManaged)
					if (!owned && !inspect && !force && value === last) continue
					if (owned && !force && value == last) {
						val context = ContextualFieldCodec.Context(holder, field.type, value, field.fieldName, true, false, registries)
						if (!contextual.shouldSyncField(value, context, false, false)) continue
					}
					required = force || owned
					current = FieldSyncHandler.encodeNetwork(registries, holder, field, value, full || !owned, readOnly || !owned)
				}
			}
			val batch = changes ?: (reuse ?: SyncChanges()).also { changes = it }
			batch.add(field.componentKey, if (required) null else cachedClientData[index], current, codec, required)
			// A joining viewer may see an intermediate value that reverts before the next poll.
			// Rebase just that field for everyone without advancing the shared baseline.
			if (readOnly && elements != null && hasClientBaseline && !SyncChanges.equalValues(cachedClientData[index], captured ?: current)) markDirty(index)
			if (!readOnly) {
				cachedClientValues[index] = when {
					empty -> EmptyContainer
					codec == null || container -> value
					else -> current
				}
				if (current !is SyncChanges) cachedClientData[index] = captured ?: current
				if (full && field.hasSyncBoth) cachedServerData[syncData.serverIndex[index]] = current
			}
		}
		if (!readOnly) {
			if (full) {
				hasClientBaseline = true
				comparison = null
				pendingClientChanges = null
			}
			resyncAll = false
			dirtySyncFields?.clear()
		}
		return changes
	}

	private fun captureChildren(children: List<ISyncManaged?>, registries: HolderLookup.Provider, full: Boolean, readOnly: Boolean, inspectContents: Boolean): SyncChanges? {
		var changes: SyncChanges? = null
		for (index in children.indices) {
			val storage = children[index]?.getSyncDataHolder() ?: continue
			val required = full || storage.isFullSyncPending()
			val child = storage.capture(registries, required, readOnly, inspectContents = inspectContents) ?: if (full) SyncChanges() else continue
			val batch = changes ?: SyncChanges().also { changes = it }
			batch.add(SyncFieldData.key(index.toString()), null, child, null, required)
		}
		return changes
	}

	private object EmptyContainer

	private fun SyncChanges?.networkData(): SyncFieldData = if (this == null) SyncFieldData.EMPTY else SyncFieldData(this)

	fun getPendingChanges(): SyncFieldData = (pendingClientChanges ?: SyncFieldData.EMPTY).also { pendingClientChanges = null }

	fun collectClientNetworkChanges(registries: RegistryAccess, force: Boolean): SyncFieldData {
		if (!force) return getPendingChanges()
		// Only the first observer can advance the baseline. Further joins must leave the
		// authoritative update owed to existing viewers intact, including a failed comparison.
		if (!hasClientBaseline) return serializeFullClientSyncData(registries)
		if (comparison != null) resyncAllFields()
		return getClientData(registries)
	}

	fun collectServerNetworkChanges(registries: RegistryAccess): SyncFieldData {
		var changes: SyncChanges? = null
		val fields = syncData.getOrderedServerUpdateFields()
		for (index in fields.indices) {
			val field = fields[index]
			val value = field.read(holder)
			val codec = if (field.canDetach) field.stream else null
			val previous = cachedServerData[index]
			val tracked = if (field.tracking != null) value as? TrackedCollection else null
			if (tracked != null && previous is CollectionWrites.Revision && previous.matches(tracked.writes)) continue
			if (tracked == null && field.tracking != null && codec != null && SyncChanges.equalValues(previous, value)) continue
			val current = if (codec != null) SyncChanges.detach(value) else value?.let { FieldNetwork.encode(FieldSyncHandler.ordinaryNetwork(field), it, registries) }
			if (SyncChanges.equalValues(previous, current)) continue
			val batch = changes ?: SyncChanges().also { changes = it }
			batch.add(field.componentKey, null, current, codec, true)
			cachedServerData[index] = tracked?.let { CollectionWrites.Revision(it.writes) } ?: current
		}
		return changes.networkData()
	}

	fun deserializeItemFieldData(registries: HolderLookup.Provider, fieldData: SyncFieldData) {
		for (field in syncData.getItemSaveFields()) {
			val savedValue = (fieldData[field.componentKey] ?: continue).orElse(null)
			FieldSyncHandler.deserializeFieldData(registries, holder, field, savedValue, false)
		}
	}

	@JvmOverloads
	fun deserializeFieldData(registries: HolderLookup.Provider, fieldData: SyncFieldData, readingClientFields: Boolean, parseExplicitNull: Boolean = false, fullSync: Boolean = false, notifyUnchangedOnFullSync: Boolean = true) {
		val fieldsToCheck = if (readingClientFields) clientFields else syncData.savedFields
		val network = fieldData.network
		val patches = fieldData.patches
		val changedClientFields = if (readingClientFields) ObjectArrayList<FieldSyncData>() else null
		for (index in fieldsToCheck.indices) {
			val field = fieldsToCheck[index]
			val key = field.componentKey
			val packed = network?.get(key)
			val saved = fieldData[key]
			// Missing entries leave the field alone. An empty Optional explicitly clears it.
			if (packed == null && saved == null) continue
			if (patches != null && key in patches) {
				require(changedClientFields != null && !fullSync) { "Element updates require an established client field" }
				applyElements(index, field, requireNotNull(packed?.orElse(null)) { "Missing element update for $key" }, registries)
				if (field.notifyClient) changedClientFields.add(field)
				continue
			}
			if (readingClientFields && cachedClientValues[index] == null && field.tracking != null) field.bind(holder, syncData.getManagedFields())
			val previousClientValue = if (readingClientFields && field.notifyClient) SyncChanges.detach(field.read(holder)) else null
			val bytes = packed?.orElse(null)
			if (packed == null) {
				FieldSyncHandler.deserializeFieldData(registries, holder, field, saved?.orElse(null), readingClientFields, parseExplicitNull, fullSync, notifyUnchangedOnFullSync)
			} else {
				val value = bytes?.let { FieldSyncHandler.decodeNetwork(registries, holder, field, it, fullSync, parseExplicitNull, notifyUnchangedOnFullSync) }
				FieldSyncHandler.applyValue(holder, field, value)
			}

			if (changedClientFields != null) {
				val currentValue = field.read(holder)
				cachedClientValues[index] = currentValue
				cachedClientData[index] = bytes ?: saved?.orElse(null)?.value
				if (field.hasSyncBoth) confirm(index, field, currentValue)
				if (field.notifyClient && shouldNotifyClientField(index, previousClientValue, currentValue, fullSync, notifyUnchangedOnFullSync)) {
					changedClientFields.add(field)
				}
			}
		}
		notifyClientFields(changedClientFields ?: return)
		if (fullSync) {
			resyncAll = false
			dirtySyncFields?.clear()
			pendingClientChanges = null
		}
	}

	private fun applyElements(index: Int, field: FieldSyncData, bytes: ByteArray, registries: HolderLookup.Provider) {
		val delta = field.stream as? CollectionDelta ?: throw IllegalArgumentException("Unexpected element update for ${field.componentKey}")
		val target = field.read(holder)
		// A menu may have speculative edits. Patch the last authoritative state in that case.
		val base = if (field.hasSyncBoth && !SyncChanges.equalValues(cachedClientData[index], target)) cachedClientData[index] else target
		requireNotNull(base) { "Missing collection for ${field.componentKey}" }
		val copy = if (target != null && CollectionCodecs.isReadOnly(target)) CollectionCodecs.construction(field.type.rawType, target) else null
		val writable = copy?.create()?.also { CollectionCodecs.update(it, base) } ?: base
		delta.apply(writable, bytes, registries)
		if (writable !== target) FieldSyncHandler.applyValue(holder, field, copy?.finish?.invoke(writable) ?: writable)
		if (field.hasSyncBoth) confirm(index, field, field.read(holder))
	}

	/** Keep speculative client writes separate from the last state confirmed by the server. */
	private fun confirm(index: Int, field: FieldSyncData, value: Any?) {
		val tracked = if (field.tracking != null) value as? TrackedCollection else null
		val confirmed = if (field.canDetach) SyncChanges.detach(value) else cachedClientData[index]
		cachedServerData[syncData.serverIndex[index]] = tracked?.let { CollectionWrites.Revision(it.writes) } ?: confirmed
		if (field.stream is CollectionDelta) cachedClientData[index] = confirmed
	}

	fun applyServerNetworkUpdate(registries: RegistryAccess, changes: SyncFieldData) {
		val result = tryApplyServerNetworkUpdate(registries, changes)
		if (!result.accepted) {
			throw IllegalArgumentException(result.rejectionReason ?: "Sync: Server field update was rejected")
		}
	}

	/**
	 * Applies a client field-update batch without exposing partially decoded or normalized values to the holder.
	 */
	fun tryApplyServerNetworkUpdate(registries: RegistryAccess, changes: SyncFieldData): ServerFieldUpdateResult {
		if (changes.isEmpty()) return ServerFieldUpdateResult.accepted(false)
		if (changes.patches != null) return ServerFieldUpdateResult.rejected("Client updates must contain complete values")

		val selectedFields = syncData.getOrderedServerUpdateFields().filter { field -> changes.fields.containsKey(field.componentKey) }
		if (selectedFields.size != changes.fields.size) {
			val selectedKeys = selectedFields.mapTo(ObjectOpenHashSet()) { field -> field.componentKey }
			val rejectedKeys = changes.fields.keys.filterNot(selectedKeys::contains)
			requestAuthoritativeServerAcks(selectedFields)
			return ServerFieldUpdateResult.rejected(
				"Sync: Server field update contains unknown or non-server-updatable fields: ${rejectedKeys.sortedBy { key -> key.toString() }}",
			)
		}
		val pendingUpdates = ObjectArrayList<PendingServerFieldUpdate>(selectedFields.size)
		try {
			// Decode and snapshot the complete batch before running any normalizer.
			for (field in selectedFields) {
				val current = field.read(holder)
				pendingUpdates.add(
					PendingServerFieldUpdate(
						field,
						current,
						when {
							current is Array<*> -> current.copyOf()
							field.handle.varType().isArray -> SyncChanges.detach(current)
							else -> CollectionCodecs.copyCurrent(field.type.rawType, current)
						},
						FieldSyncHandler.decodeServerCandidate(registries, field, changes),
					),
				)
			}

			// Normalize the complete decoded batch before committing any field.
			for (update in pendingUpdates) {
				update.candidate = normalizeServerCandidate(update)
			}

			commitServerUpdates(pendingUpdates)
		} catch (e: RuntimeException) {
			requestAuthoritativeServerAcks(selectedFields)
			return ServerFieldUpdateResult.rejected(
				e.message ?: "Sync: Server field update failed with ${e.javaClass.simpleName}",
			)
		}

		requestAuthoritativeServerAcks(selectedFields)
		var changed = false
		for (update in pendingUpdates) {
			if (!SyncChanges.equalValues(update.oldValue, update.candidate)) {
				changed = true
				holder.onFieldWrite(update.field.hasSyncBoth, update.field.hasSaveField)
				invokeServerChangeListener(update)
			}
		}
		return ServerFieldUpdateResult.accepted(changed)
	}

	@JvmOverloads
	fun applyClientNetworkUpdate(registries: RegistryAccess, changes: SyncFieldData, fullSync: Boolean = false, notifyUnchangedOnFullSync: Boolean = true) {
		deserializeFieldData(registries, changes, readingClientFields = true, parseExplicitNull = true, fullSync, notifyUnchangedOnFullSync)
	}

	private fun shouldNotifyClientField(index: Int, previous: Any?, current: Any?, fullSync: Boolean, notifyUnchangedOnFullSync: Boolean): Boolean {
		if (fullSync) {
			val received = authoritativeClientFields ?: BitSet(clientFields.size).also { authoritativeClientFields = it }
			val first = !received[index]
			received.set(index)
			if (first && notifyUnchangedOnFullSync) return true
		}
		return !SyncChanges.equalValues(previous, current)
	}

	private fun notifyClientFields(fields: Collection<FieldSyncData>) {
		for (field in fields) {
			invokeClientChangeListeners(field)
			if (field.triggerClientRerender) holder.scheduleRenderUpdate()
		}
	}

	private fun invokeClientChangeListeners(field: FieldSyncData) {
		try {
			for (changeListenerHandle: MethodHandle in field.changeListenerHandles) {
				changeListenerHandle.invoke(holder)
			}
		} catch (e: Throwable) {
			if (e is WrongMethodTypeException) {
				throw IllegalArgumentException("Invalid method signature for change listener for field ${field.fieldName} ${holder.javaClass.name}")
			}
			GTPM.LOGGER.error("Sync: Error while invoking change listener for field {}", field.fieldName, e)
		}
	}

	private fun normalizeServerCandidate(update: PendingServerFieldUpdate): Any? {
		val normalizer = update.field.serverNormalizerHandle ?: return update.candidate
		return try {
			normalizer.invoke(holder, update.candidate)
		} catch (e: Throwable) {
			throw IllegalArgumentException(
				"Sync: Server normalizer rejected field ${update.field.fieldName} of type ${update.field.type}",
				e,
			)
		}
	}

	private fun commitServerUpdates(updates: List<PendingServerFieldUpdate>) {
		var committed = 0
		try {
			for (update in updates) {
				committed++
				FieldSyncHandler.applyValue(holder, update.field, update.candidate)
			}
		} catch (e: Throwable) {
			for (index in committed - 1 downTo 0) {
				val update = updates[index]
				try {
					if (update.oldReference != null && update.oldValue != null) {
						CollectionCodecs.update(update.oldReference, update.oldValue)
					}
					if (update.field.read(holder) !== update.oldReference) update.field.handle.set(holder, update.oldReference)
				} catch (rollbackFailure: Throwable) {
					GTPM.LOGGER.error(
						"Sync: Failed to roll back field {} of type {} after server batch commit failure",
						update.field.fieldName,
						update.field.type,
						rollbackFailure,
					)
				}
			}
			throw IllegalStateException("Sync: Failed to commit server field update batch", e)
		}
	}

	private fun requestAuthoritativeServerAcks(fields: Collection<FieldSyncData>) {
		var marked = false
		for (field in fields) {
			if (field.hasSyncBoth) {
				markDirty(clientFields.indexOf(field))
				marked = true
			}
		}
		if (marked) {
			if (comparison != null) resyncAllFields() else holder.onFieldWrite(sync = true, persist = false)
		}
	}

	private fun invokeServerChangeListener(update: PendingServerFieldUpdate) {
		val listener = update.field.serverChangeListenerHandle ?: return
		try {
			listener.invoke(holder, update.oldValue, update.candidate)
		} catch (e: Throwable) {
			GTPM.LOGGER.error(
				"Sync: Error while invoking server change listener for field {} of type {}",
				update.field.fieldName,
				update.field.type,
				e,
			)
		}
	}

	private data class PendingServerFieldUpdate(val field: FieldSyncData, @field:Nullable val oldReference: Any?, @field:Nullable val oldValue: Any?, @field:Nullable var candidate: Any?)
}
