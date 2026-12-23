package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.api.sync_system.annotations.ItemSave
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.annotations.SyncToServer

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

/**
 * Information about the sync behaviour of fields with sync annotations in ISyncManaged classes
 */
@ApiStatus.Internal
class FieldSyncData(field: Field, @JvmField val handle: VarHandle, @JvmField val changeListenerHandles: List<MethodHandle>, @JvmField @field:Nullable val serverNormalizerHandle: MethodHandle?, @JvmField @field:Nullable val serverChangeListenerHandle: MethodHandle?) {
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
	val hasItemSave: Boolean

	@JvmField
	val hasSyncToClient: Boolean

	@JvmField
	val hasSyncToServer: Boolean

	@JvmField
	val hasSyncBoth: Boolean

	@JvmField
	@field:Nullable
	var codec: Codec<*>?

	@JvmField
	@field:Nullable
	var contextualCodec: ContextualFieldCodec<*>?

	internal var stream: StreamCodec<RegistryFriendlyByteBuf, Any>? = null
		private set

	internal val scalar = field.type.isPrimitive || field.type.isEnum || StateHolder::class.java.isAssignableFrom(field.type)
	internal val container = field.type.isArray || Collection::class.java.isAssignableFrom(field.type) || Map::class.java.isAssignableFrom(field.type)

	internal var canDetach = false
		private set

	@JvmField
	val type: TypeDeclaration

	init {
		val saveField = field.getAnnotation(SaveField::class.java)
		hasSaveField = saveField != null
		hasItemSave = field.isAnnotationPresent(ItemSave::class.java)
		hasSyncToClient = field.isAnnotationPresent(SyncToClient::class.java)
		hasSyncToServer = field.isAnnotationPresent(SyncToServer::class.java)
		hasSyncBoth = field.isAnnotationPresent(SyncBoth::class.java)
		nbtSaveKey = saveField?.nbtKey?.takeIf { it.isNotBlank() } ?: fieldName
		componentKey = SyncFieldData.key(nbtSaveKey)
		triggerClientRerender = field.isAnnotationPresent(RerenderOnChanged::class.java)
		codec = FieldCodecs.get(field.genericType)
		contextualCodec = FieldCodecs.getContextual(field.genericType)
		type = TypeDeclaration(field.genericType)
		if (hasSyncToClient || hasSyncBoth || hasSyncToServer) {
			stream = FieldCodecs.network(field.genericType)
			canDetach = FieldCodecs.canDetach(field.genericType)
		}
	}

	fun setCodec(codec: Codec<*>?) {
		stream = null
		canDetach = false
		this.codec = codec
		contextualCodec = null
	}

	fun setContextualCodec(contextualCodec: ContextualFieldCodec<*>?) {
		stream = null
		canDetach = false
		this.contextualCodec = contextualCodec
	}
}
