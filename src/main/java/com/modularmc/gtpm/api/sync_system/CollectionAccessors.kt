package com.modularmc.gtpm.api.sync_system

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.AbstractObject2ObjectMap
import it.unimi.dsi.fastutil.objects.AbstractObjectList
import it.unimi.dsi.fastutil.objects.AbstractObjectSet
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectIterator
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectSet

import java.util.RandomAccess
import java.util.SequencedMap
import java.util.SequencedSet

private typealias Elements = MutableList<Any?>
private typealias Keys = MutableSet<Any?>
private typealias Table = MutableMap<Any?, Any?>
private typealias LongTable = Object2LongMap<Any?>

/** Resolve an exact implementation at binding time so a custom collection keeps its own mutation rules. */
internal object CollectionAccessors {
	private val adapters = Object2ObjectOpenHashMap<Class<*>, (Any) -> TrackedCollection>()

	private inline fun <reified T : Any> register(vararg types: Class<*>, crossinline bind: (T) -> TrackedCollection) {
		for (type in types) adapters[type] = { bind(it as T) }
	}

	init {
		register<Elements>(ArrayList::class.java, ObjectArrayList::class.java) {
			list(it, Elements::get, Elements::set, Elements::add, Elements::removeAt, CollectionWrites::indexed, CollectionWrites::shifted)
		}
		register<IntArrayList>(IntArrayList::class.java) {
			ints(it, IntArrayList::getInt, IntArrayList::set, IntArrayList::add, IntArrayList::removeInt, CollectionWrites::indexed, CollectionWrites::shifted)
		}
		register<Keys>(HashSet::class.java, LinkedHashSet::class.java, ObjectOpenHashSet::class.java, ObjectLinkedOpenHashSet::class.java) {
			set(it, Keys::contains, Keys::add, Keys::remove, CollectionWrites::added, CollectionWrites::keyed)
		}
		register<Table>(HashMap::class.java, Object2ObjectOpenHashMap::class.java, Object2ObjectLinkedOpenHashMap::class.java) {
			map(it, Table::get, Table::put, Table::remove, CollectionWrites::added, CollectionWrites::keyed)
		}
		register<LongTable>(Object2LongOpenHashMap::class.java, Object2LongLinkedOpenHashMap::class.java) {
			counts(it, LongTable::getLong, LongTable::put, LongTable::removeLong, CollectionWrites::added, CollectionWrites::keyedLong)
		}
	}

	fun bind(value: Any): TrackedCollection? = adapters[value.javaClass]?.invoke(value)

	// The abstract collections route bulk and view mutations back through these primitives.
	private inline fun list(
		source: Elements,
		crossinline read: Elements.(Int) -> Any?,
		crossinline write: Elements.(Int, Any?) -> Any?,
		crossinline insert: Elements.(Int, Any?) -> Unit,
		crossinline delete: Elements.(Int) -> Any?,
		crossinline onChange: CollectionWrites.(Int, Any?) -> Unit,
		crossinline onShift: CollectionWrites.(Int) -> Unit,
	): TrackedCollection = object : AbstractObjectList<Any?>(), RandomAccess, TrackedCollection {
		override val data get() = source
		override val writes = CollectionWrites()
		override val size get() = data.size
		override fun copy() = ObjectArrayList(data)
		override fun get(index: Int) = data.read(index)
		override fun set(index: Int, element: Any?) = data.write(index, element).also { if (it != element) writes.onChange(index, it) }
		override fun add(index: Int, element: Any?) {
			data.insert(index, element)
			writes.onShift(index)
		}

		override fun removeAt(index: Int) = data.delete(index).also { writes.onShift(index) }
		override fun removeElements(from: Int, to: Int) {
			data.subList(from, to).clear()
			if (from != to) writes.onShift(from)
		}
	}

	private inline fun ints(
		source: IntArrayList,
		crossinline read: IntArrayList.(Int) -> Int,
		crossinline write: IntArrayList.(Int, Int) -> Int,
		crossinline insert: IntArrayList.(Int, Int) -> Unit,
		crossinline delete: IntArrayList.(Int) -> Int,
		crossinline onChange: CollectionWrites.(Int, Int) -> Unit,
		crossinline onShift: CollectionWrites.(Int) -> Unit,
	): TrackedCollection = object : PrimitiveAccessors.Ints(), RandomAccess, TrackedCollection {
		override val data get() = source
		override val writes = CollectionWrites()
		override val size get() = data.size
		override fun copy() = data.clone()
		override fun getInt(index: Int) = data.read(index)
		override fun setInt(index: Int, element: Int) = data.write(index, element).also { if (it != element) writes.onChange(index, it) }
		override fun add(index: Int, element: Int) {
			data.insert(index, element)
			writes.onShift(index)
		}

		override fun removeInt(index: Int) = data.delete(index).also { writes.onShift(index) }
		override fun removeElements(from: Int, to: Int) {
			data.removeElements(from, to)
			if (from != to) writes.onShift(from)
		}
	}

	private inline fun set(
		source: Keys,
		crossinline read: Keys.(Any?) -> Boolean,
		crossinline write: Keys.(Any?) -> Boolean,
		crossinline delete: Keys.(Any?) -> Boolean,
		crossinline onAdded: CollectionWrites.(Any?) -> Unit,
		crossinline onChange: CollectionWrites.(Any?, Any?) -> Unit,
	): TrackedCollection = object : AbstractObjectSet<Any?>(), TrackedCollection {
		override val data get() = source
		override val writes = CollectionWrites(source is SequencedSet<*>)
		override val size get() = data.size
		override fun copy() = if (data is SequencedSet<*>) ObjectLinkedOpenHashSet(data) else ObjectOpenHashSet(data)
		override fun contains(element: Any?) = data.read(element)
		override fun add(element: Any?) = data.write(element).also { if (it) writes.onAdded(element) }
		override fun remove(element: Any?) = data.delete(element).also { if (it) writes.onChange(element, element) }
		override fun clear() = clear(data, writes)
		override fun iterator() = tracking(data.iterator(), writes, { it }, onChange) { it }
	}

	private inline fun map(
		source: Table,
		crossinline read: Table.(Any?) -> Any?,
		crossinline write: Table.(Any?, Any?) -> Any?,
		crossinline delete: Table.(Any?) -> Any?,
		crossinline onAdded: CollectionWrites.(Any?) -> Unit,
		crossinline onChange: CollectionWrites.(Any?, Any?) -> Unit,
	): TrackedCollection = object : AbstractObject2ObjectMap<Any?, Any?>(), TrackedCollection {
		override val data get() = source
		override val writes = CollectionWrites(source is SequencedMap<*, *>)
		override val size get() = data.size
		override fun copy() = if (data is SequencedMap<*, *>) Object2ObjectLinkedOpenHashMap(data) else Object2ObjectOpenHashMap(data)
		override fun containsKey(key: Any?) = data.containsKey(key)
		override fun get(key: Any?): Any? = data.read(key)
		override fun defaultReturnValue(rv: Any?) {
			if (source is Object2ObjectMap<Any?, Any?>) source.defaultReturnValue(rv) else super.defaultReturnValue(rv)
		}
		override fun defaultReturnValue(): Any? = if (source is Object2ObjectMap<Any?, Any?>) source.defaultReturnValue() else super.defaultReturnValue()
		override fun put(key: Any?, value: Any?): Any? {
			val n = size
			val old = data.write(key, value)
			if (size != n) {
				writes.onAdded(key)
			} else if (old != value) {
				writes.onChange(key, old)
			}
			return old
		}

		override fun remove(key: Any?): Any? {
			val n = size
			return data.delete(key).also { if (n != size) writes.onChange(key, it) }
		}

		override fun clear() = clear(data.keys, writes)
		override fun object2ObjectEntrySet(): ObjectSet<Object2ObjectMap.Entry<Any?, Any?>> = Entries<Object2ObjectMap.Entry<Any?, Any?>>(this) {
			tracking(data.keys.iterator(), writes, { data.read(it) }, onChange) { k ->
				object : Object2ObjectMap.Entry<Any?, Any?> {
					override val key = k
					override val value: Any? get() = data.read(k)
					override fun setValue(newValue: Any?): Any? = put(k, newValue)
					override fun hashCode() = key.hashCode() xor value.hashCode()
					override fun equals(other: Any?) = other is Map.Entry<*, *> && key == other.key && value == other.value
				}
			}
		}
	}

	private inline fun counts(
		source: LongTable,
		crossinline read: LongTable.(Any?) -> Long,
		crossinline write: LongTable.(Any?, Long) -> Long,
		crossinline delete: LongTable.(Any?) -> Long,
		crossinline onAdded: CollectionWrites.(Any?) -> Unit,
		crossinline onChange: CollectionWrites.(Any?, Long) -> Unit,
	): TrackedCollection = object : PrimitiveAccessors.Counts(), TrackedCollection {
		override val data get() = source
		override val writes = CollectionWrites(source is SequencedMap<*, *>)
		override val size get() = data.size
		override fun copy() = if (source is Object2LongLinkedOpenHashMap<Any?>) source.clone() else Object2LongOpenHashMap(source)
		override fun containsKey(key: Any?) = data.containsKey(key)
		override fun getLong(key: Any?) = data.read(key)
		override fun defaultReturnValue(rv: Long) = data.defaultReturnValue(rv)
		override fun defaultReturnValue() = data.defaultReturnValue()
		override fun putLong(key: Any?, value: Long): Long {
			val n = size
			val old = data.write(key, value)
			if (size != n) {
				writes.onAdded(key)
			} else if (old != value) {
				writes.onChange(key, old)
			}
			return old
		}

		override fun removeLong(key: Any?): Long {
			val n = size
			return data.delete(key).also { if (n != size) writes.onChange(key, it) }
		}

		override fun clear() = clear(data.keys, writes)
		override fun object2LongEntrySet(): ObjectSet<Object2LongMap.Entry<Any?>> = Entries<Object2LongMap.Entry<Any?>>(this) {
			tracking<Any?, Long, Object2LongMap.Entry<Any?>>(data.keys.iterator(), writes, { data.read(it) }, onChange) { k ->
				object : PrimitiveAccessors.Count() {
					override val key = k
					override fun getLongValue() = data.read(k)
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
