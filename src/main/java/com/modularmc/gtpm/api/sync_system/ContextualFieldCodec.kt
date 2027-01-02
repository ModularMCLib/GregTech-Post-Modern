package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged

import net.minecraft.core.HolderLookup
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec

import com.mojang.serialization.Codec

/**
 * Supplies a value Codec for a field that must retain its owning object or existing runtime instance.
 * The context is scoped to a single save or synchronization operation on the owning game thread.
 * Codec composition controls the data shape; this interface never selects a storage format.
 */
interface ContextualFieldCodec<T : Any> {
	/** Decoding may update the existing instance in [Context.currentValue] after the payload has decoded. */
	fun codec(context: Context<T>): Codec<T>

	/** Resolve a network codec on the owning game thread. A null result uses [codec] with FieldOps. */
	fun stream(context: Context<T>): StreamCodec<RegistryFriendlyByteBuf, T>? = null

	/** Immutable values encode their complete contents and only change when the field is replaced. */
	fun isImmutable(): Boolean = false

	/**
	 * Called on the game thread at save boundaries with a non-null field. Return an immutable value
	 * covering all persisted state, or null to compare the serialized bytes. Do not consume deltas.
	 */
	fun savedValue(value: T): Any? = if (isImmutable()) value else null

	/**
	 * Read on the owner thread. Positions are wire keys, so an omitted child leaves a null slot.
	 * A null list means this codec handles the entire value itself.
	 */
	fun indexedChildren(value: T): List<@JvmWildcard ISyncManaged?>? = null

	/** Return true for a codec that maintains its own deltas and must be polled while observed. */
	fun tracksChanges(): Boolean = false

	fun shouldSyncField(value: T, context: Context<T>, fullSync: Boolean, manuallyDirty: Boolean): Boolean {
		if (!context.isClientSync || value !is ISyncManaged) return fullSync || manuallyDirty
		if (fullSync || manuallyDirty) {
			value.getSyncDataHolder().resyncAllFields()
			return true
		}
		return value.getSyncDataHolder().scanAndMarkChanges(context.lookup)
	}

	@JvmRecord
	data class Context<T>(
		val holder: Any,
		val type: TypeDeclaration,
		val currentValue: T?,
		val fieldName: String,
		val isClientSync: Boolean,
		val isClientFullSyncUpdate: Boolean,
		val lookup: HolderLookup.Provider,
		val parseExplicitNull: Boolean = false,
		val notifyUnchangedOnFullSync: Boolean = true,
		val readOnly: Boolean = false,
	)
}
