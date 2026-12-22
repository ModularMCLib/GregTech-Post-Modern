package com.modularmc.gtpm.api.sync_system.serialization

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

import com.mojang.serialization.Codec
import com.mojang.serialization.DynamicOps
import com.mojang.serialization.JavaOps
import io.netty.handler.codec.DecoderException
import io.netty.handler.codec.EncoderException
import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.bytes.ByteList
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap

/** JavaOps supplies the value model. Only ordinary codecs without a native stream use this binary format. */
internal object BinaryOps : DynamicOps<Any> by JavaOps.INSTANCE {
	fun <T : Any> stream(codec: Codec<T>): StreamCodec<RegistryFriendlyByteBuf, T> = StreamCodec.of(
		{ buffer, value -> write(buffer, codec.encodeStart(buffer.registryAccess().createSerializationContext(this), value).getOrThrow()) },
		{ buffer -> codec.parse(buffer.registryAccess().createSerializationContext(this), read(buffer, 0)).getOrThrow() },
	)

	// Only the DynamicOps value model has wire ids. Mod codecs and registration order never affect them.
	private const val LIST = 0
	private const val MAP = 1
	private val scalars = Int2ObjectOpenHashMap<FieldStream>()
	private val ids = Reference2IntOpenHashMap<Class<*>>()

	@Suppress("UNCHECKED_CAST") // Each entry is only used with the matching runtime class or its wire id.
	private fun <T : Any> scalar(id: Int, type: Class<T>, codec: StreamCodec<in RegistryFriendlyByteBuf, T>) {
		ids.put(type, id)
		scalars.put(id, codec as FieldStream)
	}

	init {
		scalar(2, Boolean::class.javaObjectType, ByteBufCodecs.BOOL)
		scalar(3, Byte::class.javaObjectType, ByteBufCodecs.BYTE)
		scalar(4, Short::class.javaObjectType, ByteBufCodecs.SHORT)
		scalar(5, Int::class.javaObjectType, ByteBufCodecs.VAR_INT)
		scalar(6, Long::class.javaObjectType, ByteBufCodecs.VAR_LONG)
		scalar(7, Float::class.javaObjectType, ByteBufCodecs.FLOAT)
		scalar(8, Double::class.javaObjectType, ByteBufCodecs.DOUBLE)
		scalar(9, String::class.java, ByteBufCodecs.STRING_UTF8)
		scalar(10, ByteList::class.java, ByteBufCodecs.BYTE_ARRAY.map(ByteArrayList::wrap, ByteList::toByteArray))
		scalar(11, IntList::class.java, FieldNetwork.ints.map(IntArrayList::wrap, IntList::toIntArray))
		scalar(12, LongList::class.java, FieldNetwork.longs.map(LongArrayList::wrap, LongList::toLongArray))
	}

	private fun write(buffer: RegistryFriendlyByteBuf, value: Any) {
		val type = when (value) {
			is ByteList -> ByteList::class.java
			is IntList -> IntList::class.java
			is LongList -> LongList::class.java
			else -> value.javaClass
		}
		val id = ids.getInt(type)
		if (id != 0) {
			buffer.writeByte(id)
			scalars.get(id).encode(buffer, value)
			return
		}
		when (value) {
			is List<*> -> {
				buffer.writeByte(LIST)
				buffer.writeVarInt(value.size)
				for (entry in value) write(buffer, requireNotNull(entry))
			}

			is Map<*, *> -> {
				buffer.writeByte(MAP)
				buffer.writeVarInt(value.size)
				for ((key, entry) in value) {
					write(buffer, requireNotNull(key))
					write(buffer, requireNotNull(entry))
				}
			}

			else -> throw EncoderException("Unsupported binary value ${value.javaClass.name}. Register a StreamCodec for its type.")
		}
	}

	private fun read(buffer: RegistryFriendlyByteBuf, depth: Int): Any {
		if (depth > 64) throw DecoderException("Binary value nesting exceeds 64 levels")
		val tag = buffer.readUnsignedByte().toInt()
		return when (tag) {
			LIST -> {
				val count = ByteBufCodecs.readCount(buffer, buffer.readableBytes())
				ObjectArrayList<Any>(minOf(count, 256)).also { list ->
					repeat(count) { list.add(read(buffer, depth + 1)) }
				}
			}

			MAP -> {
				val count = ByteBufCodecs.readCount(buffer, buffer.readableBytes() / 2)
				Object2ObjectLinkedOpenHashMap<Any, Any>(minOf(count, 256)).also { map ->
					repeat(count) { map[read(buffer, depth + 1)] = read(buffer, depth + 1) }
				}
			}

			else -> (scalars.get(tag) ?: throw DecoderException("Unknown binary value kind $tag")).decode(buffer)
		}
	}
}
