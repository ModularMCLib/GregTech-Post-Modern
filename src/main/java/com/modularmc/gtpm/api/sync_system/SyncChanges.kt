package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork
import com.modularmc.gtpm.api.sync_system.serialization.FieldStream

import net.minecraft.Util
import net.minecraft.core.BlockPos
import net.minecraft.core.RegistryAccess
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.bytes.ByteList
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet

import java.util.Objects
import java.util.Optional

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
		for (field in fields) {
			val value = field.value
			if (!field.force && equalValues(field.previous, value)) continue
			val bytes = when {
				value == null -> null

				value is SyncChanges -> {
					val child = value.encode()
					if (child.isEmpty() && !field.force) continue
					child.toBytes()
				}

				field.stream != null -> FieldNetwork.encode(field.stream, value, RegistryAccess.EMPTY)

				else -> value as ByteArray
			}
			val entries = changes ?: PackedFields(fields.size).also { changes = it }
			entries[field.key] = Optional.ofNullable(bytes)
		}
		return SyncFieldData.packed(changes ?: return SyncFieldData.EMPTY)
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

			is Array<*> -> value.copyOf()

			is BooleanArray -> value.copyOf()

			is CharArray -> value.copyOf()

			is ShortArray -> value.copyOf()

			is FloatArray -> value.copyOf()

			is DoubleArray -> value.copyOf()

			is IntArray -> value.copyOf()

			is LongArray -> value.copyOf()

			is ByteArray -> value.copyOf()

			is ByteList -> ByteArrayList(value)

			is IntList -> IntArrayList(value)

			is LongList -> LongArrayList(value)

			is Set<*> -> value.mapTo(ObjectLinkedOpenHashSet(value.size), ::detach)

			is Collection<*> -> value.mapTo(ObjectArrayList(value.size), ::detach)

			is Map<*, *> -> Object2ObjectLinkedOpenHashMap<Any?, Any?>(value.size).also { copy ->
				for ((key, element) in value) copy[detach(key)] = detach(element)
			}

			else -> value
		}

		fun equalValues(before: Any?, after: Any?): Boolean = Objects.deepEquals(before, after)

		@JvmStatic
		fun flush() {
			val work = batch.get()
			if (work.isEmpty()) return
			batch.remove()
			var start = 0
			while (start < work.size) {
				val first = start
				val end = minOf(first + 128, work.size)
				Util.backgroundExecutor().execute {
					for (i in first until end) work[i].prepare()
				}
				start = end
			}
		}
	}
}
