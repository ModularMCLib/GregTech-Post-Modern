package com.modularmc.gtpm.api.sync_system

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap

/** Owner-thread history for a single field. Only the first value before each write is needed. */
internal class CollectionWrites(private val ordered: Boolean = false) {
	/** Client submissions have their own cursor. Saves still cover aliases that predate field binding. */
	data class Revision(val source: CollectionWrites, val version: Long = source.version) {
		fun matches(current: CollectionWrites) = current === source && version == current.version
	}

	var version = 0L
		private set
	var baseSize = 0
		private set
	var full = false
		private set
	var tail = Int.MAX_VALUE
		private set
	private var keys: Object2ObjectLinkedOpenHashMap<Any?, Any?>? = null
	private var counts: Object2LongOpenHashMap<Any?>? = null
	var indices: Int2ObjectOpenHashMap<Any?>? = null
		private set
	private var watching = false
	private var sent = 0L

	val changed get() = version != sent

	fun begin(size: Int) {
		watching = true
		baseSize = size
		sent = version
		full = false
		keys?.clear()
		counts?.clear()
		indices?.clear()
		tail = Int.MAX_VALUE
	}

	fun pause() {
		watching = false
		keys = null
		counts = null
		indices = null
	}

	fun cleared() {
		version++
		full = true
		keys = null
		counts = null
		indices = null
	}

	fun added(key: Any?) {
		version++
		if (!watching || full) return
		val edits = keys ?: Object2ObjectLinkedOpenHashMap<Any?, Any?>(2).also { keys = it }
		// A deleted key inserted again moves to the end of an ordered map or set.
		if (edits.containsKey(key) || counts?.containsKey(key) == true) full = ordered else edits[key] = ABSENT
		if (edits.size > baseSize) full = true
	}

	fun keyed(key: Any?, old: Any?) {
		version++
		if (!watching || full || counts?.containsKey(key) == true) return
		val edits = keys ?: Object2ObjectLinkedOpenHashMap<Any?, Any?>(2).also { keys = it }
		if (!edits.containsKey(key)) edits[key] = old
		if (edits.size > maxOf(1, baseSize / 2)) full = true
	}

	fun keyedLong(key: Any?, old: Long) {
		version++
		if (!watching || full || keys?.containsKey(key) == true) return
		val edits = counts ?: Object2LongOpenHashMap<Any?>(2).also { counts = it }
		edits.putIfAbsent(key, old)
		if (edits.size > maxOf(1, baseSize / 2)) full = true
	}

	inline fun forEachKey(action: (Any?, Any?) -> Unit) {
		keys?.let { for ((key, value) in it) action(key, value) }
		counts?.let {
			val entries = it.object2LongEntrySet().fastIterator()
			while (entries.hasNext()) {
				val entry = entries.next()
				action(entry.key, entry.longValue)
			}
		}
	}

	fun indexed(index: Int, old: Any?) {
		version++
		if (!watching || full || index >= tail) return
		val edits = indices ?: Int2ObjectOpenHashMap<Any?>(2).also { indices = it }
		if (!edits.containsKey(index)) edits.put(index, old)
		if (edits.size > maxOf(1, baseSize / 2)) full = true
	}

	fun shifted(index: Int) {
		version++
		if (watching) tail = minOf(tail, index)
	}

	companion object {
		val ABSENT = Any()
	}
}
