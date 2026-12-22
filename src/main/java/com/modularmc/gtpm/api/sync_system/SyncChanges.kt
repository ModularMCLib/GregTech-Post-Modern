package com.modularmc.gtpm.api.sync_system

import net.minecraft.Util
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceLocation

import com.mojang.serialization.Dynamic
import it.unimi.dsi.fastutil.objects.ObjectArrayList

/** One ordered sync update. Only detached field data crosses the server tick boundary. */
internal class SyncChanges {
	private class Field(val key: ResourceLocation, val before: Tag?, val after: Tag?, val force: Boolean)

	private val fields = ObjectArrayList<Field>(4)

	@Volatile
	var result: SyncFieldData? = null
		private set

	fun add(key: ResourceLocation, before: Tag?, after: Tag?, force: Boolean) {
		fields.add(Field(key, before, after, force))
	}

	fun submit() {
		result = null
		batch.get().add(this)
	}

	private fun compare() {
		var changes: SyncFieldData.Builder? = null
		for (field in fields) {
			if (!field.force && field.before == field.after) continue
			if (changes == null) changes = SyncFieldData.builder()
			changes.put(field.key, field.after?.let { Dynamic(NbtOps.INSTANCE, it) })
		}
		fields.clear()
		result = changes?.build() ?: SyncFieldData.EMPTY
	}

	companion object {
		private val batch = ThreadLocal.withInitial { ObjectArrayList<SyncChanges>() }

		@JvmStatic
		fun flush() {
			val work = batch.get()
			if (work.isEmpty()) return
			batch.remove()
			Util.backgroundExecutor().execute {
				for (update in work) update.compare()
			}
		}
	}
}
