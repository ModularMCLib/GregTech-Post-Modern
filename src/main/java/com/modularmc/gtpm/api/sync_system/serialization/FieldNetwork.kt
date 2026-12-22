package com.modularmc.gtpm.api.sync_system.serialization

import com.modularmc.gtpm.api.sync_system.FieldCodecs

import net.minecraft.core.HolderLookup
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.neoforged.neoforge.network.connection.ConnectionType

import io.netty.buffer.Unpooled
import io.netty.handler.codec.DecoderException
import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.bytes.ByteList
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet

import java.lang.reflect.Type
import java.util.Optional

import java.lang.reflect.Array as ReflectArray

internal typealias FieldStream = StreamCodec<RegistryFriendlyByteBuf, Any>

internal object FieldNetwork {
	val ints: StreamCodec<RegistryFriendlyByteBuf, IntArray> = StreamCodec.of({ buffer, value -> buffer.writeVarIntArray(value) }, { it.readVarIntArray() })
	val longs: StreamCodec<RegistryFriendlyByteBuf, LongArray> = StreamCodec.of({ buffer, value -> buffer.writeLongArray(value) }, { it.readLongArray() })

	val byteList = ByteBufCodecs.BYTE_ARRAY.map<ByteList>(ByteArrayList::wrap, ByteList::toByteArray)
	val intList = ints.map<IntList>(IntArrayList::wrap, IntList::toIntArray)
	val longList = longs.map<LongList>(LongArrayList::wrap, LongList::toLongArray)

	fun <T : Any> encode(stream: StreamCodec<RegistryFriendlyByteBuf, T>, value: T, lookup: HolderLookup.Provider): ByteArray {
		val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(64), lookup as RegistryAccess, ConnectionType.NEOFORGE)
		return try {
			stream.encode(buffer, value)
			ByteArray(buffer.readableBytes()).also { buffer.readBytes(it) }
		} finally {
			buffer.release()
		}
	}

	fun <T : Any> decode(stream: StreamCodec<RegistryFriendlyByteBuf, T>, bytes: ByteArray, lookup: HolderLookup.Provider): T {
		val buffer = RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), lookup as RegistryAccess, ConnectionType.NEOFORGE)
		return try {
			val value = stream.decode(buffer)
			if (buffer.isReadable) throw DecoderException("Trailing bytes in sync field")
			value
		} finally {
			buffer.release()
		}
	}

	private fun element(type: Type): FieldStream? {
		FieldCodecs.network(type)?.let { return it }
		if (FieldCodecs.getContextual(type) != null) return null
		return FieldCodecs.getTyped<Any>(type)?.let(FieldOps::stream)
	}

	private fun nullable(stream: FieldStream) = ByteBufCodecs.optional(stream).map({ it.orElse(null) }, { Optional.ofNullable(it) })

	@Suppress("UNCHECKED_CAST") // The resolved element streams and collection factory share the declared generic type.
	fun container(type: Type, raw: Class<*>): FieldStream? {
		when (raw) {
			ByteList::class.java, ByteArrayList::class.java -> return byteList as FieldStream
			IntList::class.java, IntArrayList::class.java -> return intList as FieldStream
			LongList::class.java, LongArrayList::class.java -> return longList as FieldStream
		}
		if (raw.isArray) {
			val component = raw.componentType
			val child = element(component) ?: return null
			val stream = if (component.isPrimitive) child else nullable(child)
			return StreamCodec.of(
				{ buffer, array ->
					val size = ReflectArray.getLength(array)
					buffer.writeVarInt(size)
					for (i in 0 until size) stream.encode(buffer, ReflectArray.get(array, i))
				},
				{ buffer ->
					val size = ByteBufCodecs.readCount(buffer, buffer.readableBytes())
					ReflectArray.newInstance(component, size).also { array ->
						for (i in 0 until size) ReflectArray.set(array, i, stream.decode(buffer))
					}
				},
			)
		}
		val map = Map::class.java.isAssignableFrom(raw)
		val args = Types.arguments(type, if (map) Map::class.java else Collection::class.java) ?: return null
		val first = nullable(element(args[0]) ?: return null)
		val factory = when (raw) {
			Map::class.java -> CollectionCodecs.Construction({ Object2ObjectLinkedOpenHashMap<Any?, Any?>() })
			Collection::class.java, List::class.java -> CollectionCodecs.Construction({ ObjectArrayList<Any?>() })
			Set::class.java -> CollectionCodecs.Construction({ ObjectLinkedOpenHashSet<Any?>() })
			else -> CollectionCodecs.construction(type, null)
		}
		val stream = if (map) {
			val second = nullable(element(args[1]) ?: return null)
			ByteBufCodecs.map<RegistryFriendlyByteBuf, Any?, Any?, MutableMap<Any?, Any?>>(
				{ factory.create() as MutableMap<Any?, Any?> },
				first,
				second,
			)
		} else {
			ByteBufCodecs.collection<RegistryFriendlyByteBuf, Any?, MutableCollection<Any?>>(
				{ factory.create() as MutableCollection<Any?> },
				first,
			)
		}
		return (stream as FieldStream).map(factory.finish) { it }
	}
}
