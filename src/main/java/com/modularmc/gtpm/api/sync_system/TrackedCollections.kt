package com.modularmc.gtpm.api.sync_system

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.AbstractObject2ObjectMap
import it.unimi.dsi.fastutil.objects.AbstractObjectList
import it.unimi.dsi.fastutil.objects.AbstractObjectSet
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectIterator
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet

import java.util.RandomAccess

/** One field owns the history. The abstract collections route bulk and view mutations through the tracked primitives. */
internal class TrackedObjectList<E> :
	AbstractObjectList<E>(),
	RandomAccess,
	TrackedCollection {
	override val data = ObjectArrayList<E>()
	override val writes = CollectionWrites()
	override val size get() = data.size
	override fun copy() = data.clone()
	override fun get(index: Int): E = data[index]
	override fun set(index: Int, element: E): E = data.set(index, element).also { if (it != element) writes.indexed(index, it) }
	override fun add(index: Int, element: E) {
		data.add(index, element)
		writes.shifted(index)
	}

	override fun removeAt(index: Int): E = data.removeAt(index).also { writes.shifted(index) }
	override fun removeElements(from: Int, to: Int) {
		data.removeElements(from, to)
		if (from != to) writes.shifted(from)
	}
}

internal class TrackedIntList :
	PrimitiveAccessors.Ints(),
	RandomAccess,
	TrackedCollection {
	override val data = IntArrayList()
	override val writes = CollectionWrites()
	override val size get() = data.size
	override fun copy() = data.clone()
	override fun getInt(index: Int) = data.getInt(index)
	override fun setInt(index: Int, element: Int) = data.set(index, element).also { if (it != element) writes.indexed(index, it) }
	override fun add(index: Int, element: Int) {
		data.add(index, element)
		writes.shifted(index)
	}

	override fun removeInt(index: Int) = data.removeInt(index).also { writes.shifted(index) }
	override fun removeElements(from: Int, to: Int) {
		data.removeElements(from, to)
		if (from != to) writes.shifted(from)
	}
}

internal class TrackedObjectSet<E> :
	AbstractObjectSet<E>(),
	TrackedCollection {
	override val data = ObjectOpenHashSet<E>()
	override val writes = CollectionWrites()
	override val size get() = data.size
	override fun copy() = data.clone()
	override fun contains(element: E) = data.contains(element)
	override fun add(element: E) = data.add(element).also { if (it) writes.added(element) }
	override fun remove(element: E) = data.remove(element).also { if (it) writes.keyed(element, element) }
	override fun clear() = clear(data, writes)
	override fun iterator() = tracking(data.iterator(), writes, { it }, CollectionWrites::keyed) { it }
}

internal class TrackedObjectMap<K, V> :
	AbstractObject2ObjectMap<K, V>(),
	TrackedCollection {
	override val data = Object2ObjectLinkedOpenHashMap<K, V>()
	override val writes = CollectionWrites(ordered = true)
	override val size get() = data.size
	override fun copy() = data.clone()
	override fun containsKey(key: K) = data.containsKey(key)
	override fun get(key: K): V? = data[key]
	override fun defaultReturnValue(rv: V) = data.defaultReturnValue(rv)
	override fun defaultReturnValue(): V = data.defaultReturnValue()
	override fun put(key: K, value: V): V? {
		val n = size
		val old = data.put(key, value)
		if (size != n) {
			writes.added(key)
		} else if (old != value) {
			writes.keyed(key, old)
		}
		return old
	}

	override fun remove(key: K): V? {
		val n = size
		return data.remove(key).also { if (n != size) writes.keyed(key, it) }
	}

	override fun clear() = clear(data.keys, writes)
	override fun object2ObjectEntrySet(): ObjectSet<Object2ObjectMap.Entry<K, V>> = Entries<Object2ObjectMap.Entry<K, V>>(this) {
		tracking(data.keys.iterator(), writes, { data[it] }, CollectionWrites::keyed) { k ->
			object : Object2ObjectMap.Entry<K, V> {
				override val key = k
				override val value: V get() = data.getValue(k)
				override fun setValue(newValue: V): V = value.also { put(k, newValue) }
				override fun hashCode() = key.hashCode() xor value.hashCode()
				override fun equals(other: Any?) = other is Map.Entry<*, *> && key == other.key && value == other.value
			}
		}
	}
}

/** The ME queue exposes insertion order. Removing and reinserting a key must also synchronize its new position. */
internal class TrackedObject2LongMap<K> :
	PrimitiveAccessors.Counts<K>(),
	TrackedCollection {
	override val data = Object2LongLinkedOpenHashMap<K>()
	override val writes = CollectionWrites(ordered = true)
	override val size get() = data.size
	override fun copy() = data.clone()
	override fun containsKey(key: K) = data.containsKey(key)
	override fun getLong(key: Any?) = data.getLong(key)
	override fun defaultReturnValue(rv: Long) = data.defaultReturnValue(rv)
	override fun defaultReturnValue() = data.defaultReturnValue()
	override fun putLong(key: K, value: Long): Long {
		val n = size
		val old = data.put(key, value)
		if (size != n) {
			writes.added(key)
		} else if (old != value) {
			writes.keyedLong(key, old)
		}
		return old
	}

	override fun removeLong(key: Any?): Long {
		val n = size
		return data.removeLong(key).also { if (n != size) writes.keyedLong(key, it) }
	}

	override fun clear() = clear(data.keys, writes)
	override fun object2LongEntrySet(): ObjectSet<Object2LongMap.Entry<K>> = Entries<Object2LongMap.Entry<K>>(this) {
		tracking<K, Long, Object2LongMap.Entry<K>>(data.keys.iterator(), writes, { data.getLong(it) }, CollectionWrites::keyedLong) { k ->
			object : PrimitiveAccessors.Count<K>() {
				override val key = k
				override fun getLongValue() = data.getLong(k)
				override fun setLong(value: Long) = putLong(k, value)
				override fun hashCode() = key.hashCode() xor longValue.hashCode()
				override fun equals(other: Any?) = other is Map.Entry<*, *> && key == other.key && longValue == other.value
			}
		}
	}
}

// Keep E erased. A specialized Kotlin entry set would reject plain Map.Entry in contains/remove.
private class Entries<E>(private val map: MutableMap<*, *>, private val entries: () -> ObjectIterator<E>) : AbstractObjectSet<E>() {
	override val size get() = map.size
	override fun iterator() = entries()
	override fun contains(element: E) = element is Map.Entry<*, *> && map.containsKey(element.key) && map[element.key] == element.value
	override fun remove(element: E): Boolean {
		if (element !is Map.Entry<*, *> || !contains(element)) return false
		map.remove(element.key)
		return true
	}
}

private fun clear(keys: MutableSet<*>, writes: CollectionWrites) {
	if (keys.isEmpty()) return
	keys.clear()
	writes.cleared()
}

private inline fun <K, V, E> tracking(keys: MutableIterator<K>, writes: CollectionWrites, crossinline old: (K) -> V, crossinline onChange: CollectionWrites.(K, V) -> Unit, crossinline entry: (K) -> E): ObjectIterator<E> = object : ObjectIterator<E> {
	private var current: K? = null
	override fun hasNext() = keys.hasNext()
	override fun next() = entry(keys.next().also { current = it })

	@Suppress("UNCHECKED_CAST") // The backing iterator enforces next before remove, including nullable keys.
	override fun remove() {
		val key = current as K
		val value = old(key)
		keys.remove()
		writes.onChange(key, value)
	}
}

/** Internal owner-thread access for the field synchronizer. One field consumes the history. */
internal interface TrackedCollection {
	/** Original implementation used to resolve the storage codec and ordering policy. */
	val data: Any

	/** Current element count for the next patch base. */
	val size: Int

	/** Tracks writes without retaining a reference to a machine or a world. */
	val writes: CollectionWrites

	/** Returns independent storage for a full packet when the declared elements are immutable. */
	fun copy(): Any
}
