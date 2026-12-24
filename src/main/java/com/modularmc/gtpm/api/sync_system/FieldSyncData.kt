package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.serialization.CollectionDelta

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.state.StateHolder

import com.mojang.serialization.Codec
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.Nullable

import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodType
import java.lang.invoke.VarHandle
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * Information about the sync behaviour of fields with sync annotations in ISyncManaged classes
 */
@ApiStatus.Internal
class FieldSyncData internal constructor(
	field: Field,
	@JvmField val handle: VarHandle,
	@JvmField val changeListenerHandles: List<MethodHandle>,
	@JvmField @field:Nullable val serverNormalizerHandle: MethodHandle?,
	@JvmField @field:Nullable val serverChangeListenerHandle: MethodHandle?,
	saveField: SaveField?,
	@JvmField val hasItemSave: Boolean,
	@JvmField val hasSyncToClient: Boolean,
	@JvmField val hasSyncToServer: Boolean,
	@JvmField val hasSyncBoth: Boolean,
) {
	// Adapt once per declared field instead of resolving the variable VarHandle signature on every read.
	private val getter = handle.toMethodHandle(VarHandle.AccessMode.GET).asType(MethodType.genericMethodType(1))

	internal fun read(owner: Any): Any? = getter.invokeExact(owner)

	@JvmField
	val fieldName: String = field.name

	@JvmField
	val nbtSaveKey: String

	@JvmField
	val componentKey: ResourceLocation

	@JvmField
	val triggerClientRerender: Boolean

	@JvmField
	val hasSaveField: Boolean

	@JvmField
	@field:Nullable
	var codec: Codec<*>?

	@JvmField
	@field:Nullable
	var contextualCodec: ContextualFieldCodec<*>?

	/** All calls use a value read from this field or decoded by its registered codec. */
	@Suppress("UNCHECKED_CAST")
	internal val contextual: ContextualFieldCodec<Any>? get() = contextualCodec as ContextualFieldCodec<Any>?

	internal var stream: StreamCodec<RegistryFriendlyByteBuf, Any>? = null
		private set

	internal var tracking: CollectionDelta? = null
		private set

	// Final fields keep their original instance and use a content snapshot instead of an accessor.
	private val canInstallAccessor = field.type.isInterface && Modifier.isPrivate(field.modifiers) && handle.isAccessModeSupported(VarHandle.AccessMode.SET)

	/** Install a registered accessor only during field binding. Later replacement values may belong to another owner. */
	internal fun bind(owner: Any, fields: List<FieldSyncData>): Any? {
		val value = read(owner) ?: return null
		if (tracking == null || value is TrackedCollection || !canInstallAccessor) return value
		if (fields.any { it !== this && it.container && it.read(owner) === value }) return value
		val tracked = CollectionAccessors.bind(value) ?: return value
		if (!handle.varType().isInstance(tracked)) return value
		handle.set(owner, tracked)
		return tracked
	}

	internal val notifyClient: Boolean get() = triggerClientRerender || changeListenerHandles.isNotEmpty()
	internal val scalar = field.type.isPrimitive || field.type.isEnum || StateHolder::class.java.isAssignableFrom(field.type)
	internal val container = field.type.isArray || Collection::class.java.isAssignableFrom(field.type) || Map::class.java.isAssignableFrom(field.type)

	internal var canDetach = false
		private set

	@JvmField
	val type: TypeDeclaration

	init {
		hasSaveField = saveField != null
		nbtSaveKey = saveField?.nbtKey?.takeIf { it.isNotBlank() } ?: fieldName
		componentKey = SyncFieldData.key(nbtSaveKey)
		triggerClientRerender = field.isAnnotationPresent(RerenderOnChanged::class.java)
		codec = FieldCodecs.get(field.genericType)
		contextualCodec = FieldCodecs.getContextual(field.genericType)
		type = TypeDeclaration(field.genericType)
		if (hasSyncToClient || hasSyncBoth || hasSyncToServer) {
			val network = FieldCodecs.network(field.genericType)
			canDetach = FieldCodecs.canDetach(field.genericType)
			stream = if (container && network != null && (hasSyncToClient || (hasSyncBoth && canDetach))) {
				CollectionDelta.create(field.genericType, network) ?: network
			} else {
				network
			}
			if (canInstallAccessor || Modifier.isFinal(field.modifiers)) {
				tracking = (stream as? CollectionDelta)?.takeIf { it.trackable }
			}
		}
	}

	fun setCodec(codec: Codec<*>?) {
		stream = null
		tracking = null
		canDetach = false
		this.codec = codec
		contextualCodec = null
	}

	fun setContextualCodec(contextualCodec: ContextualFieldCodec<*>?) {
		stream = null
		tracking = null
		canDetach = false
		this.contextualCodec = contextualCodec
	}
}
