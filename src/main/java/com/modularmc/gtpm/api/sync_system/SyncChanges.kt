package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM

import net.minecraft.Util
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation

import com.google.gson.JsonElement
import com.mojang.serialization.Codec
import com.mojang.serialization.Dynamic
import com.mojang.serialization.JsonOps
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList

/** A detached update tree. No holder, player, registry lookup or world escapes into the worker. */
internal class SyncChanges {
	private class Field(val key: ResourceLocation, val previous: Any?, val value: Any?, val codec: Codec<Any>?, val force: Boolean)

	private val fields = ObjectArrayList<Field>(2)

	@Volatile
	var result: SyncFieldData? = null
		private set

	@Volatile
	var failed = false
		private set

	fun add(key: ResourceLocation, previous: Any?, value: Any?, codec: Codec<Any>?, force: Boolean) {
		fields.add(Field(key, previous, value, codec, force))
	}

	fun submit() {
		result = null
		batch.get().add(this)
	}

	fun encode(): SyncFieldData {
		var changes: SyncFieldData.Builder? = null
		for (field in fields) {
			val value = field.value
			if (!field.force && equalValues(field.previous, value)) continue
			val child = (value as? SyncChanges)?.encode()
			if (child != null && child.isEmpty() && !field.force) continue
			val builder = changes ?: SyncFieldData.builder().also { changes = it }
			when {
				child != null -> builder.put(field.key, child)
				value == null -> builder.put(field.key, null)
				field.codec != null -> builder.put(field.key, field.codec, value)
				else -> builder.put(field.key, Dynamic(JsonOps.INSTANCE, value as JsonElement))
			}
		}
		return changes?.build() ?: SyncFieldData.EMPTY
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

			is IntArray -> value.copyOf()

			is LongArray -> value.copyOf()

			is ByteArray -> value.copyOf()

			is Collection<*> -> value.mapTo(ObjectArrayList(value.size), ::detach)

			is Map<*, *> -> Object2ObjectLinkedOpenHashMap<Any?, Any?>(value.size).also { copy ->
				for ((key, element) in value) copy[detach(key)] = detach(element)
			}

			else -> value
		}

		fun equalValues(before: Any?, after: Any?): Boolean = when {
			before is IntArray && after is IntArray -> before.contentEquals(after)
			before is LongArray && after is LongArray -> before.contentEquals(after)
			before is ByteArray && after is ByteArray -> before.contentEquals(after)
			else -> before == after
		}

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
