package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.serialization.CollectionDelta
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork
import com.modularmc.gtpm.api.sync_system.serialization.FieldStream

import net.minecraft.Util
import net.minecraft.core.BlockPos
import net.minecraft.core.RegistryAccess
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack

import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.bytes.ByteList
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.Object2LongMaps
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Objects
import java.util.Optional
import java.util.SequencedMap
import java.util.SequencedSet
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/** A detached update tree. No holder, player, registry lookup or world escapes into the worker. */
internal class SyncChanges {
	private class Field(val key: ResourceLocation, val previous: Any?, val value: Any?, val stream: FieldStream?, val force: Boolean)

	private val fields = ObjectArrayList<Field>(2)

	@Volatile
	var result: SyncFieldData? = null
		private set

	@Volatile
	var failed = false
		private set

	fun add(key: ResourceLocation, previous: Any?, value: Any?, stream: FieldStream?, force: Boolean) {
		fields.add(Field(key, previous, value, stream, force))
	}

	fun submit() {
		result = null
		batch.get().add(this)
	}

	fun encode(): SyncFieldData {
		var changes: PackedFields? = null
		var patches: ObjectOpenHashSet<ResourceLocation>? = null
		for (field in fields) {
			val value = field.value
			val encoded = when {
				value is CollectionDelta.Pending -> value.encode(RegistryAccess.EMPTY)

				field.stream is CollectionDelta && field.previous != null && value != null ->
					field.stream.changes(field.previous, value, RegistryAccess.EMPTY) ?: continue

				!field.force && equalValues(field.previous, value) -> continue

				value == null -> null

				value is SyncChanges -> {
					val child = value.encode()
					if (child.isEmpty() && !field.force) continue
					child.toBytes()
				}

				field.stream != null -> FieldNetwork.encode(field.stream, value, RegistryAccess.EMPTY)

				else -> value
			}
			val bytes = if (encoded is CollectionDelta.Patch) {
				(patches ?: ObjectOpenHashSet<ResourceLocation>().also { patches = it }).add(field.key)
				encoded.bytes
			} else {
				encoded as ByteArray?
			}
			val entries = changes ?: PackedFields(fields.size).also { changes = it }
			entries[field.key] = Optional.ofNullable(bytes)
		}
		return SyncFieldData.packed(changes ?: return SyncFieldData.EMPTY, patches)
	}

	private fun prepare() {
		try {
			val data = encode()
			if (!data.isEmpty()) data.toBytes()
			fields.clear()
			result = data
		} catch (error: RuntimeException) {
			GTPM.LOGGER.error("Sync: Failed to encode {}, requesting a full update", fields.map { it.key }, error)
			failed = true
		}
	}

	companion object {
		private val batch = ThreadLocal.withInitial { ObjectArrayList<SyncChanges>() }

		fun detach(value: Any?): Any? = when (value) {
			is BlockPos -> value.immutable()

			is ItemStack -> value.copy()

			is FluidStack -> value.copy()

			is Array<*> -> Array(value.size) { detach(value[it]) }

			is BooleanArray -> value.copyOf()

			is CharArray -> value.copyOf()

			is ShortArray -> value.copyOf()

			is FloatArray -> value.copyOf()

			is DoubleArray -> value.copyOf()

			is IntArray -> value.copyOf()

			is LongArray -> value.copyOf()

			is ByteArray -> value.copyOf()

			// Only CollectionDelta.capture can assume immutable elements. Other snapshots must detach them too.
			is TrackedCollection -> detach(value.data)

			is ByteList -> ByteArrayList(value)

			is IntList -> IntArrayList(value)

			is LongList -> LongArrayList(value)

			is SequencedSet<*> -> value.mapTo(ObjectLinkedOpenHashSet(value.size), ::detach)

			is Set<*> -> value.mapTo(ObjectOpenHashSet(value.size), ::detach)

			is Collection<*> -> value.mapTo(ObjectArrayList(value.size), ::detach)

			is Object2LongMap<*> -> {
				val copy: Object2LongMap<Any?> = if (value is SequencedMap<*, *>) Object2LongLinkedOpenHashMap(value.size) else Object2LongOpenHashMap(value.size)
				val entries = Object2LongMaps.fastIterator(value)
				while (entries.hasNext()) {
					val entry = entries.next()
					copy.put(detach(entry.key), entry.longValue)
				}
				copy
			}

			is Map<*, *> -> {
				val copy: Object2ObjectMap<Any?, Any?> = if (value is SequencedMap<*, *>) Object2ObjectLinkedOpenHashMap(value.size) else Object2ObjectOpenHashMap(value.size)
				for ((key, element) in value) copy[detach(key)] = detach(element)
				copy
			}

			else -> value
		}

		private fun sameOrder(before: Collection<*>, after: Collection<*>): Boolean {
			if (before.size != after.size) return false
			val other = after.iterator()
			for (value in before) if (!equalValues(value, other.next())) return false
			return true
		}

		// Compare primitive amounts without boxing. Linked ME queues also expose their insertion order.
		private fun sameCounts(before: Object2LongMap<*>, after: Object2LongMap<*>): Boolean {
			if (before.size != after.size) return false
			if (before.isEmpty()) return true
			val entries = Object2LongMaps.fastIterator(before)
			val ordered = if (before is SequencedMap<*, *>) Object2LongMaps.fastIterator(after) else null
			while (entries.hasNext()) {
				val entry = entries.next()
				if (ordered != null) {
					val other = ordered.next()
					if (!equalValues(entry.key, other.key) || entry.longValue != other.longValue) return false
				} else {
					val amount = after.getLong(entry.key)
					if (amount != entry.longValue || (amount == after.defaultReturnValue() && !after.containsKey(entry.key))) return false
				}
			}
			return true
		}

		fun equalValues(before: Any?, after: Any?): Boolean = when {
			before === after -> true

			before is ByteArray && after is ByteArray -> before.contentEquals(after)

			before is ItemStack && after is ItemStack -> ItemStack.matches(before, after)

			before is FluidStack && after is FluidStack -> FluidStack.matches(before, after)

			before is Array<*> && after is Array<*> -> before.size == after.size && before.indices.all { equalValues(before[it], after[it]) }

			before is Object2LongMap<*> && after is Object2LongMap<*> -> sameCounts(before, after)

			before is Map<*, *> && after is Map<*, *> -> {
				if (before.size != after.size) {
					false
				} else if (before is SequencedMap<*, *>) {
					val other = after.entries.iterator()
					before.all { (key, value) ->
						val entry = other.next()
						equalValues(key, entry.key) && equalValues(value, entry.value)
					}
				} else {
					before.all { (key, value) -> after.containsKey(key) && equalValues(value, after[key]) }
				}
			}

			before is SequencedSet<*> && after is Set<*> -> sameOrder(before, after)

			before is List<*> && after is List<*> -> sameOrder(before, after)

			else -> Objects.deepEquals(before, after)
		}

		@JvmStatic
		fun flush() = flush(Util.backgroundExecutor())

		fun flush(executor: Executor) {
			val work = batch.get()
			if (work.isEmpty()) return
			batch.remove()
			var start = 0
			while (start < work.size) {
				val first = start
				val end = minOf(first + 128, work.size)
				try {
					executor.execute {
						for (i in first until end) work[i].prepare()
					}
				} catch (failure: RejectedExecutionException) {
					for (i in first until work.size) work[i].failed = true
					GTPM.LOGGER.warn("Sync worker rejected the batch, requesting full updates", failure)
					return
				}
				start = end
			}
		}
	}
}
