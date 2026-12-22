package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.serialization.BinaryOps
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork

import net.minecraft.core.HolderLookup
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.Dynamic
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap

import java.nio.ByteBuffer
import java.util.Optional

import java.util.Map.copyOf as immutableCopyOf

/**
 * Field data shared by persistence and network synchronization.
 *
 * Missing keys mean "unchanged"; an empty value means the field was explicitly set to `null`.
 */
private typealias StoredFields = Map<ResourceLocation, Optional<Dynamic<*>>>
internal typealias PackedFields = Object2ObjectLinkedOpenHashMap<ResourceLocation, Optional<ByteArray>>

class SyncFieldData private constructor(private val stored: StoredFields?, private val packed: PackedFields?, private val deferred: Lazy<SyncFieldData>?) {
	constructor(fields: Map<ResourceLocation, @JvmSuppressWildcards Optional<Dynamic<*>>>) : this(immutableCopyOf(fields), null, null)
	internal constructor(changes: SyncChanges) : this(null, null, lazy(LazyThreadSafetyMode.PUBLICATION, changes::encode))

	internal val network: PackedFields? get() = packed ?: deferred?.value?.packed

	@get:JvmName("fields")
	val fields: Map<ResourceLocation, *> get() = stored ?: network!!

	@Volatile
	private var encoded: ByteArray? = null

	/** Used for tick batching without materializing deferred chunk or menu opens. */
	fun encodedSize(): Int = encoded?.size ?: 0

	/** A completed delta shares its bytes across all tracking connections. */
	fun toBytes(): ByteArray = encoded ?: FieldNetwork.encode(STREAM, this, RegistryAccess.EMPTY).also { encoded = it }

	fun isEmpty(): Boolean = stored?.isEmpty() ?: (packed?.isEmpty() == true)

	operator fun contains(key: ResourceLocation): Boolean = fields.containsKey(key)

	operator fun get(key: ResourceLocation): Optional<Dynamic<*>>? = stored?.get(key)

	fun <T : Any> read(key: ResourceLocation, codec: Codec<T>): T? {
		if (stored != null) return codec.parse(stored[key]?.orElse(null) ?: return null).getOrThrow()
		return read(key, codec, RegistryAccess.EMPTY)
	}

	fun <T : Any> read(key: ResourceLocation, codec: Codec<T>, registries: HolderLookup.Provider): T? {
		if (stored == null) {
			val bytes = network!![key]?.orElse(null) ?: return null
			if (codec === CODEC) {
				@Suppress("UNCHECKED_CAST") // The caller requested this exact nested field type.
				return fromBytes(bytes) as T
			}
			return FieldNetwork.decode(FieldCodecs.network(codec), bytes, registries)
		}
		val value = stored[key]?.orElse(null) ?: return null
		val ops = registries.createSerializationContext(BinaryOps)
		return codec.parse(ops, value.convert(ops).value).getOrThrow()
	}

	override fun equals(other: Any?): Boolean = this === other || (other is SyncFieldData && fields == other.fields)

	override fun hashCode(): Int = fields.hashCode()

	override fun toString(): String = "SyncFieldData[fields=$fields]"

	class Builder {
		private val fields: MutableMap<ResourceLocation, Optional<Dynamic<*>>> = Object2ObjectLinkedOpenHashMap()

		fun putAll(data: SyncFieldData): Builder = apply { fields.putAll(requireNotNull(data.stored)) }

		fun remove(key: ResourceLocation): Builder = apply { fields.remove(key) }

		fun put(key: ResourceLocation, value: Dynamic<*>?): Builder {
			fields[key] = Optional.ofNullable(value)
			return this
		}

		fun put(key: ResourceLocation, value: String): Builder = put(key, Codec.STRING, value)

		fun put(key: ResourceLocation, value: Boolean): Builder = put(key, Codec.BOOL, value)

		fun put(key: ResourceLocation, value: Int): Builder = put(key, Codec.INT, value)

		fun put(key: ResourceLocation, value: Long): Builder = put(key, Codec.LONG, value)

		fun put(key: ResourceLocation, value: SyncFieldData): Builder = put(key, CODEC, value)

		fun <T> put(key: ResourceLocation, codec: Codec<T>, value: T): Builder = put(
			key,
			Dynamic(BinaryOps, codec.encodeStart(BinaryOps, value).getOrThrow()),
		)

		fun <T> put(key: ResourceLocation, codec: Codec<T>, value: T, registries: HolderLookup.Provider): Builder {
			val ops = registries.createSerializationContext(BinaryOps)
			return put(key, Dynamic(ops, codec.encodeStart(ops, value).getOrThrow()))
		}

		fun build(): SyncFieldData = if (fields.isEmpty()) EMPTY else SyncFieldData(fields)
	}

	companion object {
		@JvmField
		val EMPTY = SyncFieldData(emptyMap())

		private val persisted = Codec.unboundedMap(ResourceLocation.CODEC, Codec.PASSTHROUGH.optionalFieldOf("value").codec())
			.xmap(::SyncFieldData) { requireNotNull(it.stored) }

		/** Saved maps retain their original format. Contextual codecs can also embed a packed child update. */
		@JvmField
		val CODEC: Codec<SyncFieldData> = Codec.either(persisted, Codec.BYTE_BUFFER).xmap(
			{ data -> data.map({ it }, { buffer -> fromBytes(ByteArray(buffer.remaining()).also { buffer.duplicate().get(it) }) }) },
			{ data -> if (data.stored != null) Either.left(data) else Either.right(ByteBuffer.wrap(data.toBytes())) },
		)

		private val entries = ByteBufCodecs.map<RegistryFriendlyByteBuf, ResourceLocation, Optional<ByteArray>, Object2ObjectLinkedOpenHashMap<ResourceLocation, Optional<ByteArray>>>(
			{ Object2ObjectLinkedOpenHashMap(it) },
			ResourceLocation.STREAM_CODEC,
			ByteBufCodecs.optional(ByteBufCodecs.BYTE_ARRAY),
		)
		private val STREAM: StreamCodec<RegistryFriendlyByteBuf, SyncFieldData> = ByteBufCodecs.either(entries, BinaryOps.stream(persisted))
			.map({ it.map(::packed, { value -> value }) }, { data ->
				val fields = if (data === EMPTY) PackedFields(0) else data.network
				if (fields == null) Either.right(data) else Either.left(fields)
			})

		internal fun packed(fields: PackedFields): SyncFieldData = if (fields.isEmpty()) EMPTY else SyncFieldData(null, fields, null)

		@JvmStatic
		fun fromBytes(bytes: ByteArray): SyncFieldData = FieldNetwork.decode(STREAM, bytes, RegistryAccess.EMPTY)

		init {
			FieldCodecs.register(SyncFieldData::class.java, CODEC, STREAM)
		}

		@JvmStatic
		fun builder(): Builder = Builder()

		@JvmStatic
		fun key(key: String): ResourceLocation = if (key.indexOf(':') >= 0) {
			ResourceLocation.parse(key)
		} else {
			GTPM.id(escapePath(key))
		}

		private fun escapePath(key: String): String {
			val path = StringBuilder(key.length)
			for (character in key) {
				if (
					character in 'a'..'z' || character in '0'..'9' ||
					character == '_' || character == '-' || character == '.' || character == '/'
				) {
					path.append(character)
				} else {
					path.append("_u")
					val hex = character.code.toString(16)
					repeat(4 - hex.length) {
						path.append('0')
					}
					path.append(hex)
				}
			}
			return path.toString()
		}
	}
}
