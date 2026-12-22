package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.serialization.CollectionCodecs

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.RegistryAccess
import net.minecraft.world.level.block.state.StateHolder

import com.mojang.serialization.Dynamic
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet
import org.jetbrains.annotations.Nullable

import java.lang.invoke.MethodHandle
import java.lang.invoke.WrongMethodTypeException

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
	private val cachedClientValues: MutableMap<FieldSyncData, Any?> = Reference2ReferenceOpenHashMap()
	private val cachedClientData: MutableMap<FieldSyncData, Any?> = Reference2ReferenceOpenHashMap()
	private val cachedServerData: MutableMap<FieldSyncData, Any?> = Reference2ReferenceOpenHashMap()
	private val dirtySyncFields: ObjectSet<String> = ObjectOpenHashSet()
	private val authoritativeClientFields: ObjectSet<FieldSyncData> = ObjectOpenHashSet()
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
				val child = field.handle.get(value)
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
	private var resyncAll = true
	private var comparison: SyncChanges? = null

	init {
		for (field in syncData.getClientSyncFields()) {
			cachedClientValues[field] = field.handle.get(holder)
		}
	}

	/**
	 * Instructs the sync system that this field has been updated and must be synced with clients.
	 *
	 * @param fieldName The field that has changed.
	 */
	fun markClientSyncFieldDirty(fieldName: String) {
		dirtySyncFields.add(fieldName)
		holder.markAsChanged()
	}

	fun resyncAllFields() {
		comparison = null
		resyncAll = true
		holder.markAsChanged()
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
		val field = syncData.getClientSyncFields().singleOrNull { candidate -> candidate.fieldName == fieldName }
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

	fun serializeToSaveFieldData(registries: HolderLookup.Provider): SyncFieldData {
		val builder = SyncFieldData.builder()
		for (field in syncData.getServerSaveFields()) {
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
	fun pollClientChanges(registries: RegistryAccess): SyncFieldData {
		if (isFullSyncPending()) return serializeFullClientSyncData(registries)
		val pending = comparison
		val ready = if (pending == null) SyncFieldData.EMPTY else pending.result ?: return SyncFieldData.EMPTY
		comparison = capture(registries, full = false, reuse = pending)
		comparison?.submit()
		return ready
	}

	private fun capture(registries: HolderLookup.Provider, full: Boolean, readOnly: Boolean = false, reuse: SyncChanges? = null): SyncChanges? {
		var changes: SyncChanges? = null
		for (field in syncData.getClientSyncFields()) {
			val value = field.handle.get(holder)
			val last = cachedClientValues[field]
			val force = full || dirtySyncFields.contains(field.fieldName)
			val codec = if (field.canDetach) FieldSyncHandler.ordinaryCodec(field) else null

			@Suppress("UNCHECKED_CAST") // Typed by the field handle used above.
			val contextual = field.contextualCodec as ContextualFieldCodec<Any>?
			val container = value is Map<*, *> || value is Collection<*> || field.handle.varType().isArray
			val empty = when (value) {
				is Collection<*> -> value.isEmpty()
				is Map<*, *> -> value.isEmpty()
				else -> false
			}
			if (!force) {
				if (empty && last === EmptyContainer) continue
				if (value === last && (value == null || value is Enum<*> || value is StateHolder<*, *> || contextual?.isImmutable() == true)) continue
				if (codec != null && !container && value == last) continue
			}

			val current: Any?
			var required = force || value == null
			val children = if (value != null && contextual != null && !container) contextual.indexedChildren(value) else null
			when {
				value == null -> current = null

				codec != null -> current = detach(value)

				contextual === ISyncManaged.CODEC && value is ISyncManaged -> {
					val child = value.getSyncDataHolder()
					required = force || value !== last || child.isFullSyncPending()
					current = child.capture(registries, required, readOnly) ?: if (required) SyncChanges() else continue
				}

				children != null -> {
					required = force || value !== last
					current = captureChildren(children, registries, required, readOnly) ?: if (required) SyncChanges() else continue
				}

				else -> {
					val owned = contextual != null && !contextual.isImmutable() && !container
					if (owned && !force && value == last) {
						val context = ContextualFieldCodec.Context(holder, field.type, value, field.fieldName, true, false, registries)
						if (!contextual.shouldSyncField(value, context, false, false)) continue
					}
					required = force || owned
					val encoded = FieldSyncHandler.serializeFieldData(registries, holder, field, true, full || !owned, readOnly || !owned)
					current = encoded?.value
				}
			}
			val batch = changes ?: (reuse ?: SyncChanges()).also { changes = it }
			batch.add(field.componentKey, if (required) null else cachedClientData[field], current, codec, required)
			if (!readOnly) {
				cachedClientValues[field] = when {
					empty -> EmptyContainer
					codec == null -> value
					else -> current
				}
				if (current !is SyncChanges) cachedClientData[field] = current
				if (full && field.hasSyncBoth) cachedServerData[field] = current
			}
		}
		if (!readOnly) {
			if (full) {
				comparison = null
				pendingClientChanges = null
			}
			resyncAll = false
			dirtySyncFields.clear()
		}
		return changes
	}

	private fun captureChildren(children: List<ISyncManaged>, registries: HolderLookup.Provider, full: Boolean, readOnly: Boolean): SyncChanges? {
		var changes: SyncChanges? = null
		for (index in children.indices) {
			val storage = children[index].getSyncDataHolder()
			val required = full || storage.isFullSyncPending()
			val child = storage.capture(registries, required, readOnly) ?: if (full) SyncChanges() else continue
			val batch = changes ?: SyncChanges().also { changes = it }
			batch.add(SyncFieldData.key(index.toString()), null, child, null, required)
		}
		return changes
	}

	private object EmptyContainer

	private fun detach(value: Any?): Any? = when (value) {
		is BlockPos -> value.immutable()

		is IntArray -> value.copyOf()

		is LongArray -> value.copyOf()

		is ByteArray -> value.copyOf()

		is Collection<*> -> value.mapTo(ObjectArrayList(value.size), ::detach)

		is Map<*, *> -> Object2ObjectLinkedOpenHashMap<Any?, Any?>(value.size).also { copy ->
			for ((key, element) in value) copy[detach(key)] = detach(element)
		}

		else -> value
	}

	private fun SyncChanges?.networkData(): SyncFieldData = if (this == null) SyncFieldData.EMPTY else SyncFieldData(this)

	fun getPendingChanges(): SyncFieldData = (pendingClientChanges ?: SyncFieldData.EMPTY).also { pendingClientChanges = null }

	fun collectClientNetworkChanges(registries: RegistryAccess, force: Boolean): SyncFieldData {
		if (force) {
			if (comparison != null) {
				resyncAllFields()
				return getClientData(registries)
			}
			pendingClientChanges = serializeFullClientSyncData(registries)
		}

		return getPendingChanges()
	}

	fun collectServerNetworkChanges(registries: RegistryAccess): SyncFieldData {
		var changes: SyncChanges? = null
		for (field in syncData.getOrderedServerUpdateFields()) {
			val codec = if (field.canDetach) FieldSyncHandler.ordinaryCodec(field) else null
			val current = if (codec == null) {
				FieldSyncHandler.encodeDetachedServerCandidate(registries, holder, field)?.value
			} else {
				detach(field.handle.get(holder))
			}
			if (SyncChanges.equalValues(cachedServerData[field], current)) continue
			val batch = changes ?: SyncChanges().also { changes = it }
			batch.add(field.componentKey, null, current, codec, true)
			cachedServerData[field] = current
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
		val fieldsToCheck = if (readingClientFields) syncData.getClientSyncFields() else syncData.getServerSaveFields()
		val changedClientFields = ObjectArrayList<FieldSyncData>()
		for (field in fieldsToCheck) {
			val savedValue = (fieldData[field.componentKey] ?: continue).orElse(null)
			val previousClientValue = if (readingClientFields) {
				copyClientValue(field.handle.get(holder))
			} else {
				null
			}
			FieldSyncHandler.deserializeFieldData(
				registries,
				holder,
				field,
				savedValue,
				readingClientFields,
				parseExplicitNull,
				fullSync = fullSync,
				notifyUnchangedOnFullSync = notifyUnchangedOnFullSync,
			)

			if (readingClientFields) {
				val currentValue = field.handle.get(holder)
				cachedClientValues[field] = currentValue
				cachedClientData[field] = savedValue?.value
				if (field.hasSyncBoth) {
					cachedServerData[field] = if (field.canDetach) detach(currentValue) else savedValue?.value
				}
				if (shouldNotifyClientField(
						field,
						previousClientValue,
						currentValue,
						fullSync,
						notifyUnchangedOnFullSync,
					)
				) {
					changedClientFields.add(field)
				}
			}
		}
		notifyClientFields(changedClientFields)
		if (readingClientFields && fullSync) {
			resyncAll = false
			dirtySyncFields.clear()
			pendingClientChanges = null
		}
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
				val encodedValue = changes[field.componentKey]?.orElse(null)
				val current = field.handle.get(holder)
				pendingUpdates.add(
					PendingServerFieldUpdate(
						field,
						current,
						CollectionCodecs.copyCurrent(field.type.rawType, current),
						FieldSyncHandler.decodeDetachedServerCandidate(registries, field, encodedValue),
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
			if (update.oldValue != update.candidate) {
				changed = true
				invokeServerChangeListener(update)
			}
		}
		return ServerFieldUpdateResult.accepted(changed)
	}

	@JvmOverloads
	fun applyClientNetworkUpdate(registries: RegistryAccess, changes: SyncFieldData, fullSync: Boolean = false, notifyUnchangedOnFullSync: Boolean = true) {
		deserializeFieldData(registries, changes, readingClientFields = true, parseExplicitNull = true, fullSync, notifyUnchangedOnFullSync)
	}

	private fun copyClientValue(value: Any?): Any? = when (value) {
		is Map<*, *> -> value.entries.associateTo(LinkedHashMap(value.size)) { entry ->
			copyClientValue(entry.key) to copyClientValue(entry.value)
		}

		is Set<*> -> value.mapTo(LinkedHashSet(value.size), ::copyClientValue)

		is Collection<*> -> value.map(::copyClientValue)

		is Array<*> -> value.copyOf()

		is BooleanArray -> value.copyOf()

		is ByteArray -> value.copyOf()

		is CharArray -> value.copyOf()

		is ShortArray -> value.copyOf()

		is IntArray -> value.copyOf()

		is LongArray -> value.copyOf()

		is FloatArray -> value.copyOf()

		is DoubleArray -> value.copyOf()

		else -> value
	}

	private fun clientValuesEqual(previous: Any?, current: Any?): Boolean = when {
		previous is Array<*> && current is Array<*> -> previous.contentDeepEquals(current)
		previous is BooleanArray && current is BooleanArray -> previous.contentEquals(current)
		previous is ByteArray && current is ByteArray -> previous.contentEquals(current)
		previous is CharArray && current is CharArray -> previous.contentEquals(current)
		previous is ShortArray && current is ShortArray -> previous.contentEquals(current)
		previous is IntArray && current is IntArray -> previous.contentEquals(current)
		previous is LongArray && current is LongArray -> previous.contentEquals(current)
		previous is FloatArray && current is FloatArray -> previous.contentEquals(current)
		previous is DoubleArray && current is DoubleArray -> previous.contentEquals(current)
		else -> previous == current
	}

	private fun shouldNotifyClientField(field: FieldSyncData, previous: Any?, current: Any?, fullSync: Boolean, notifyUnchangedOnFullSync: Boolean): Boolean {
		val firstAuthoritativeSync = fullSync && authoritativeClientFields.add(field)
		return (firstAuthoritativeSync && notifyUnchangedOnFullSync) || !clientValuesEqual(previous, current)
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
					if (update.field.handle.get(holder) !== update.oldReference) update.field.handle.set(holder, update.oldReference)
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
				dirtySyncFields.add(field.fieldName)
				marked = true
			}
		}
		if (marked) {
			if (comparison != null) resyncAllFields() else holder.markAsChanged()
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
