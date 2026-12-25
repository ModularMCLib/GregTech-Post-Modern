package com.modularmc.gtpm.api.sync_system.serialization

import com.modularmc.gtpm.api.sync_system.CollectionWrites
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.SyncChanges
import com.modularmc.gtpm.api.sync_system.TrackedCollection

import net.minecraft.core.HolderLookup
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

import io.netty.handler.codec.DecoderException
import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.lang.reflect.Type
import java.util.Optional
import java.util.SequencedMap
import java.util.SequencedSet

import java.lang.reflect.Array as ReflectArray

/** A field's ordinary stream is still used for initial values, replacements and dense changes. */
internal class CollectionDelta private constructor(val trackable: Boolean, private val full: FieldStream, private val element: StreamCodec<RegistryFriendlyByteBuf, Optional<Any>>, private val key: StreamCodec<RegistryFriendlyByteBuf, Optional<Any>>?) : FieldStream by full {
	class Patch(val bytes: ByteArray)

	/** Only immutable entries leave the owner thread. A full replacement uses the regular field stream. */
	class Pending(val encode: (HolderLookup.Provider) -> Patch)

	fun capture(value: TrackedCollection, replace: Boolean, detach: Boolean, lookup: HolderLookup.Provider): Any? {
		val update = if (replace) value else collect(value.writes, value) ?: return null
		if (update is Pending) return if (detach) update else update.encode(lookup)
		return if (detach) value.copy() else FieldNetwork.encode(full, value, lookup)
	}

	private fun collect(writes: CollectionWrites, after: Any): Any? {
		val base = writes.baseSize
		val size = length(after)
		if (writes.full || size == 0) return after
		if (after is List<*>) {
			val tail = writes.tail
			if (size - tail > size / 2) return after
			val indices = IntArrayList(2)
			writes.indices?.let { old ->
				val entries = old.int2ObjectEntrySet().fastIterator()
				while (entries.hasNext()) {
					val entry = entries.next()
					val index = entry.intKey
					if (index < tail && entry.value != after[index]) indices.add(index)
				}
			}
			if (indices.size > 1) indices.sort(null)
			for (i in tail until size) indices.add(i)
			if (indices.size * 2 > size) return after
			if (indices.isEmpty() && size == base) return null
			val values = Array(indices.size) { after[indices.getInt(it)] }
			return Pending { lookup -> writeIndices(base, size, indices, lookup) { j, _ -> values[j] } }
		}

		val map = after as? Map<*, *>
		val keys = map?.keys ?: after as Set<*>
		val removed = ObjectArrayList<Any?>(1)
		val changed = ObjectArrayList<Any?>(1)
		val values = ObjectArrayList<Any?>(1)
		writes.forEachKey { k, old ->
			if (k !in keys) {
				if (old !== CollectionWrites.ABSENT) removed.add(k)
			} else if (old === CollectionWrites.ABSENT || (map != null && old != map[k])) {
				changed.add(k)
				if (map != null) values.add(map[k])
			}
		}
		if (removed.size + changed.size > size / 2) return after
		if (removed.isEmpty() && changed.isEmpty()) return null
		return Pending { lookup -> writeKeys(base, removed, changed, lookup) { j, _ -> values[j] } }
	}

	/** Return null for an unchanged field. Only stable, detached values may reach a worker. */
	fun changes(before: Any, after: Any, lookup: HolderLookup.Provider): Any? {
		if (after is Map<*, *> && before is Map<*, *>) return keyed(before.keys, after.keys, before, after, lookup)
		if (after is Set<*> && before is Set<*>) return keyed(before, after, null, null, lookup)
		return indexed(before, after, lookup)
	}

	private fun indexed(before: Any, after: Any, lookup: HolderLookup.Provider): Any? {
		val size = length(after)
		val oldSize = length(before)
		if (size != oldSize && after !is List<*>) return FieldNetwork.encode(full, after, lookup)
		val changed = IntArrayList()
		for (i in 0 until size) {
			if (i < oldSize && sameIndex(before, after, i)) continue
			changed.add(i)
			if (changed.size * 2 > size) return FieldNetwork.encode(full, after, lookup)
		}
		if (changed.isEmpty() && size == oldSize) return null
		if (size == 0) return FieldNetwork.encode(full, after, lookup)
		return writeIndices(oldSize, size, changed, lookup) { _, i -> at(after, i) }
	}

	private inline fun writeIndices(oldSize: Int, size: Int, changed: IntArrayList, lookup: HolderLookup.Provider, value: (Int, Int) -> Any?): Patch = Patch(
		FieldNetwork.write(lookup) { buffer ->
			buffer.writeVarInt(oldSize)
			buffer.writeVarInt(size)
			buffer.writeVarInt(changed.size)
			for (j in changed.indices) {
				val i = changed.getInt(j)
				buffer.writeVarInt(i)
				element.encode(buffer, Optional.ofNullable(value(j, i)))
			}
		},
	)

	private fun keyed(oldKeys: Set<*>, keys: Set<*>, before: Map<*, *>?, after: Map<*, *>?, lookup: HolderLookup.Provider): Any? {
		val removed = ObjectArrayList<Any?>()
		val changed = ObjectArrayList<Any?>()
		val limit = keys.size / 2
		val longs = before is Object2LongMap<*> && after is Object2LongMap<*>
		var additions = 0
		for (k in keys) {
			if (longs) {
				val old = before.getLong(k)
				if (old != before.defaultReturnValue() || before.containsKey(k)) {
					if (old == after.getLong(k)) continue
				} else {
					additions++
				}
			} else {
				val old = before?.get(k)
				if (old != null || k in oldKeys) {
					if (after == null || SyncChanges.equalValues(old, after[k])) continue
				} else {
					additions++
				}
			}
			changed.add(k)
			if (changed.size > limit) return FieldNetwork.encode(full, after ?: keys, lookup)
		}
		if (oldKeys.size + additions != keys.size) {
			for (k in oldKeys) {
				if (k !in keys) removed.add(k)
				if (removed.size + changed.size > limit) return FieldNetwork.encode(full, after ?: keys, lookup)
			}
		}
		// Deletions preserve the order of surviving keys. New keys can only be appended.
		if (after is SequencedMap<*, *> || keys is SequencedSet<*>) {
			val ordered = keys.iterator()
			for (k in oldKeys) {
				if (removed.isNotEmpty() && k !in keys) continue
				if (ordered.next() != k) return FieldNetwork.encode(full, after ?: keys, lookup)
			}
		}
		if (removed.isEmpty() && changed.isEmpty()) return null
		return writeKeys(oldKeys.size, removed, changed, lookup) { _, k -> after?.get(k) }
	}

	private inline fun writeKeys(oldSize: Int, removed: ObjectArrayList<Any?>, changed: ObjectArrayList<Any?>, lookup: HolderLookup.Provider, value: (Int, Any?) -> Any?): Patch {
		val keysCodec = key ?: element
		return Patch(
			FieldNetwork.write(lookup) { buffer ->
				buffer.writeVarInt(oldSize)
				buffer.writeVarInt(removed.size)
				for (k in removed) keysCodec.encode(buffer, Optional.ofNullable(k))
				buffer.writeVarInt(changed.size)
				for (j in changed.indices) {
					val k = changed[j]
					keysCodec.encode(buffer, Optional.ofNullable(k))
					if (key != null) element.encode(buffer, Optional.ofNullable(value(j, k)))
				}
			},
		)
	}

	/** Decode the entire patch before editing the live collection, including checking for trailing bytes. */
	fun apply(current: Any, bytes: ByteArray, lookup: HolderLookup.Provider) {
		val commit = FieldNetwork.read(bytes, lookup) { buffer ->
			val base = buffer.readVarInt()
			if (base != length(current)) throw DecoderException("Collection update has a different base size")
			if (current is Map<*, *> || current is Set<*>) readKeys(buffer, current) else readIndices(buffer, current, base)
		}
		commit()
	}

	@Suppress("UNCHECKED_CAST") // The field stream and target use the same declared list element type.
	private fun readIndices(buffer: RegistryFriendlyByteBuf, current: Any, base: Int): () -> Unit {
		val size = buffer.readVarInt()
		val count = ByteBufCodecs.readCount(buffer, buffer.readableBytes())
		if (size < 0 || size.toLong() > base.toLong() + count || (size != base && (current !is List<*> || JavaCollections.isFixedSize(current)))) {
			throw DecoderException("Invalid collection update length")
		}
		val indices = IntArray(count)
		val values = arrayOfNulls<Any>(count)
		var last = -1
		var end = base
		for (i in indices.indices) {
			val index = buffer.readVarInt()
			if (index <= last || index >= size || index > end) throw DecoderException("Invalid element index $index")
			if (index == end) end++
			last = index
			indices[i] = index
			values[i] = element.decode(buffer).orElse(null)
		}
		if (end < size) throw DecoderException("Incomplete list extension")
		return {
			if (current is MutableList<*>) {
				val target = current as MutableList<Any?>
				if (size < base) target.subList(size, base).clear()
				for (i in indices.indices) {
					if (indices[i] < base) target[indices[i]] = values[i] else target.add(values[i])
				}
			} else {
				for (i in indices.indices) ReflectArray.set(current, indices[i], values[i])
			}
		}
	}

	@Suppress("UNCHECKED_CAST") // The field stream resolves map keys and values from the target declaration.
	private fun readKeys(buffer: RegistryFriendlyByteBuf, current: Any): () -> Unit {
		val keys = key ?: element
		val removed = Array(ByteBufCodecs.readCount(buffer, buffer.readableBytes())) { keys.decode(buffer).orElse(null) }
		val count = ByteBufCodecs.readCount(buffer, buffer.readableBytes())
		if (current is MutableMap<*, *>) {
			val target = current as MutableMap<Any?, Any?>
			val updates = arrayOfNulls<Any>(count * 2)
			for (i in 0 until count) {
				updates[2 * i] = keys.decode(buffer).orElse(null)
				updates[2 * i + 1] = element.decode(buffer).orElse(null)
			}
			return {
				for (k in removed) target.remove(k)
				for (i in 0 until count) target[updates[2 * i]] = updates[2 * i + 1]
			}
		}
		val target = current as MutableSet<Any?>
		val added = Array(count) { keys.decode(buffer).orElse(null) }
		return {
			for (k in removed) target.remove(k)
			for (k in added) target.add(k)
		}
	}

	private fun length(value: Any) = when (value) {
		is Collection<*> -> value.size
		is Map<*, *> -> value.size
		else -> ReflectArray.getLength(value)
	}

	private fun at(value: Any, index: Int): Any? = if (value is List<*>) value[index] else ReflectArray.get(value, index)

	private fun sameIndex(a: Any, b: Any, i: Int): Boolean = when (a) {
		is IntArray -> a[i] == (b as IntArray)[i]
		is LongArray -> a[i] == (b as LongArray)[i]
		is ByteArray -> a[i] == (b as ByteArray)[i]
		is LongArrayList -> a.getLong(i) == (b as LongArrayList).getLong(i)
		is ByteArrayList -> a.getByte(i) == (b as ByteArrayList).getByte(i)
		is IntArrayList -> a.getInt(i) == (b as IntArrayList).getInt(i)
		else -> SyncChanges.equalValues(at(a, i), at(b, i))
	}

	companion object {
		fun create(type: Type, stream: FieldStream): CollectionDelta? {
			val raw = Types.raw(type) ?: return null
			val map = Map::class.java.isAssignableFrom(raw)
			if (!map && !raw.isArray && !List::class.java.isAssignableFrom(raw) && !Set::class.java.isAssignableFrom(raw)) return null
			val types = if (raw.isArray) listOf(raw.componentType) else Types.arguments(type, if (map) Map::class.java else Collection::class.java) ?: return null
			if (!FieldCodecs.supportsElements(type, raw) || !types.all(FieldCodecs::canCompare)) return null
			// Removals need keys with stable equality across a round-trip.
			if ((map || Set::class.java.isAssignableFrom(raw)) && !FieldCodecs.isStableKey(types.first())) return null
			val child = FieldCodecs.network(types.last()) ?: return null
			val keys = if (map) ByteBufCodecs.optional(FieldCodecs.network(types.first()) ?: return null) else null
			val trackable = types.all(FieldCodecs::isImmutableElement)
			return CollectionDelta(trackable, stream, ByteBufCodecs.optional(child), keys)
		}
	}
}
