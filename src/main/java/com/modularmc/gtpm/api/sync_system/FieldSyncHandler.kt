package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.serialization.CollectionCodecs
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork
import com.modularmc.gtpm.api.sync_system.serialization.FieldOps
import com.modularmc.gtpm.api.sync_system.serialization.FieldStream

import net.minecraft.core.HolderLookup

import com.mojang.serialization.Codec
import com.mojang.serialization.Dynamic
import com.mojang.serialization.JavaOps
import it.unimi.dsi.fastutil.bytes.ByteArrayList
import org.jetbrains.annotations.ApiStatus

import java.lang.invoke.VarHandle

import java.lang.reflect.Array as ReflectArray

@ApiStatus.Internal
object FieldSyncHandler {
	@JvmStatic
	fun serializeFieldData(registries: HolderLookup.Provider, holder: Any, field: FieldSyncData, writeClientFields: Boolean, fullSync: Boolean, readOnly: Boolean = false): Dynamic<*>? {
		val value = field.handle.get(holder) ?: return null
		val codec = codec(registries, holder, field, value, writeClientFields, fullSync, readOnly = readOnly)
		val ops = registries.createSerializationContext(FieldOps)
		return Dynamic(ops, codec.encodeStart(ops, value).getOrThrow())
	}

	internal fun ordinaryNetwork(field: FieldSyncData): FieldStream = field.stream ?: FieldOps.stream(ordinaryCodec(field))

	internal fun encodeNetwork(registries: HolderLookup.Provider, holder: Any, field: FieldSyncData, value: Any, full: Boolean, readOnly: Boolean): ByteArray {
		field.stream?.let { return FieldNetwork.encode(it, value, registries) }
		val context = ContextualFieldCodec.Context(holder, field.type, value, field.fieldName, true, full, registries, readOnly = readOnly)
		val contextual = field.contextual()
		val stream = contextual?.stream(context) ?: FieldOps.stream(contextual?.codec(context) ?: ordinaryCodec(field))
		return FieldNetwork.encode(stream, value, registries)
	}

	internal fun decodeNetwork(registries: HolderLookup.Provider, holder: Any, field: FieldSyncData, bytes: ByteArray, full: Boolean, parseExplicitNull: Boolean, notify: Boolean): Any {
		field.stream?.let { return FieldNetwork.decode(it, bytes, registries) }
		val current = field.handle.get(holder)
		val context = ContextualFieldCodec.Context(holder, field.type, current, field.fieldName, true, full, registries, parseExplicitNull, notify)
		val contextual = field.contextual()
		contextual?.stream(context)?.let { return FieldNetwork.decode(it, bytes, registries) }
		val codec = contextual?.codec(context) ?: ordinaryCodec(field)
		if (contextual === ISyncManaged.CODEC || (current != null && contextual?.indexedChildren(current) != null)) {
			return codec.parse(JavaOps.INSTANCE, ByteArrayList.wrap(bytes)).getOrThrow()
		}
		return FieldNetwork.decode(FieldOps.stream(codec), bytes, registries)
	}

	internal fun decodeServerCandidate(registries: HolderLookup.Provider, field: FieldSyncData, data: SyncFieldData): Any? {
		val key = field.componentKey
		val bytes = data.network?.get(key)?.orElse(null)
		return if (bytes != null) {
			FieldNetwork.decode(ordinaryNetwork(field), bytes, registries)
		} else {
			decode(registries, ordinaryCodec(field), data[key]?.orElse(null))
		}
	}

	@JvmOverloads
	@JvmStatic
	fun deserializeFieldData(registries: HolderLookup.Provider, holder: Any, field: FieldSyncData, savedValue: Dynamic<*>?, readingClientFields: Boolean, parseExplicitNull: Boolean = false, fullSync: Boolean = false, notifyUnchangedOnFullSync: Boolean = true) {
		val current = field.handle.get(holder)
		val result = if (savedValue == null) {
			null
		} else {
			decode(
				registries,
				codec(registries, holder, field, current, readingClientFields, fullSync, parseExplicitNull, notifyUnchangedOnFullSync),
				savedValue,
			)
		}
		applyValue(holder, field, result)
	}

	/** Updates mutable container contents so field consumers keep their existing references. */
	@JvmStatic
	fun applyValue(holder: Any, field: FieldSyncData, value: Any?) {
		val current = field.handle.get(holder)
		if (value === current) return
		if (current != null && value != null && CollectionCodecs.update(current, value)) return
		if (current != null && field.handle.varType().isArray) {
			require(field.handle.isAccessModeSupported(VarHandle.AccessMode.SET)) { "Sync: expected ${ReflectArray.getLength(current)} elements for ${field.fieldName}" }
		}
		field.handle.set(holder, value)
	}

	@Suppress("UNCHECKED_CAST") // Field metadata binds this codec to the declared type of the current value.
	private fun FieldSyncData.contextual() = contextualCodec as ContextualFieldCodec<Any>?

	private fun codec(registries: HolderLookup.Provider, holder: Any, field: FieldSyncData, current: Any?, clientSync: Boolean, fullSync: Boolean, parseExplicitNull: Boolean = false, notifyUnchangedOnFullSync: Boolean = true, readOnly: Boolean = false): Codec<Any> =
		field.contextual()?.codec(ContextualFieldCodec.Context(holder, field.type, current, field.fieldName, clientSync, fullSync, registries, parseExplicitNull, notifyUnchangedOnFullSync, readOnly))
			?: ordinaryCodec(field)

	@Suppress("UNCHECKED_CAST")
	internal fun ordinaryCodec(field: FieldSyncData): Codec<Any> = field.codec as Codec<Any>? ?: throw IllegalArgumentException("Sync: missing Codec for ${field.fieldName}: ${field.type}")

	private fun <T, V> decode(registries: HolderLookup.Provider, codec: Codec<T>, value: Dynamic<V>?): T? {
		if (value == null) return null
		val ops = registries.createSerializationContext(value.ops)
		return codec.parse(ops, value.value).getOrThrow()
	}
}
