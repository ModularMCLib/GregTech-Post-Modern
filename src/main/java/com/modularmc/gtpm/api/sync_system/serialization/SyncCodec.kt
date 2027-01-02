package com.modularmc.gtpm.api.sync_system.serialization

import com.modularmc.gtpm.api.sync_system.ClassSyncData
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.FieldSyncData
import com.modularmc.gtpm.api.sync_system.FieldSyncHandler

import net.minecraft.resources.RegistryOps
import net.neoforged.neoforge.common.CommonHooks

import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.DynamicOps

import java.util.function.Supplier

/** Reads saved fields into a caller-created value; field bindings share the synchronization metadata. */
internal class SyncCodec<T : Any>(private val factory: Supplier<T>) : Codec<T> {
	override fun <D> decode(ops: DynamicOps<D>, input: D): DataResult<Pair<T, D>> = read(factory.get(), ops, input).map { Pair.of(it, ops.empty()) }

	override fun <D> encode(input: T, ops: DynamicOps<D>, prefix: D): DataResult<D> = write(input, ops, prefix)

	companion object {
		private fun FieldSyncData.codecFor(holder: Any, current: Any?, ops: DynamicOps<*>): Codec<Any> {
			val binding = contextual
			if (binding == null || ops !is RegistryOps<*>) return FieldSyncHandler.ordinaryCodec(this)
			val lookup = CommonHooks.extractLookupProvider(ops)
			return binding.codec(ContextualFieldCodec.Context(holder, type, current, fieldName, false, false, lookup))
		}

		private fun <T : Any, D> read(value: T, ops: DynamicOps<D>, input: D): DataResult<T> = ops.getMap(input).flatMap { map ->
			try {
				for (field in ClassSyncData.getClassData(value.javaClass).savedFields) {
					val encoded = map.get(field.nbtSaveKey) ?: continue
					val decoded = field.codecFor(value, field.read(value), ops).parse(ops, encoded).getOrThrow()
					FieldSyncHandler.applyValue(value, field, decoded)
				}
				DataResult.success(value)
			} catch (exception: RuntimeException) {
				DataResult.error { "Cannot decode ${value.javaClass.name}: ${exception.message}" }
			}
		}

		private fun <D> write(value: Any, ops: DynamicOps<D>, prefix: D): DataResult<D> {
			val builder = ops.mapBuilder()
			for (field in ClassSyncData.getClassData(value.javaClass).savedFields) {
				val current = field.read(value) ?: continue
				builder.add(field.nbtSaveKey, field.codecFor(value, current, ops).encodeStart(ops, current))
			}
			return builder.build(prefix)
		}
	}
}
