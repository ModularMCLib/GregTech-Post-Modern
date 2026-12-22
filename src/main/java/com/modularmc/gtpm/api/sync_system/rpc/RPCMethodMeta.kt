package com.modularmc.gtpm.api.sync_system.rpc

import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.SyncChanges
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.serialization.BinaryOps
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Cached communication schema. No managed instance is retained by class metadata. */
class RPCMethodMeta(private val method: Method) {
	private val hasSender = method.parameterTypes.firstOrNull() == RPCSender::class.java
	private val argumentTypes = method.genericParameterTypes.drop(if (hasSender) 1 else 0)
	private val keys = Array(argumentTypes.size) { SyncFieldData.key(it.toString()) }
	private val detached = BooleanArray(argumentTypes.size) { index ->
		val type = argumentTypes[index]
		type == SyncFieldData::class.java || FieldCodecs.canDetach(type)
	}
	private val codecs by lazy(LazyThreadSafetyMode.PUBLICATION) {
		Array(argumentTypes.size) { index ->
			val type = argumentTypes[index]
			FieldCodecs.network(type) ?: BinaryOps.stream(FieldCodecs.getTyped<Any>(type) ?: error("No RPC codec for $type in $method"))
		}
	}

	init {
		method.trySetAccessible()
	}

	fun arguments(args: Array<out Any>): SyncFieldData {
		if (args.isEmpty()) return SyncFieldData.EMPTY
		val fields = SyncChanges()
		for (index in codecs.indices) {
			val value = args[index]
			val codec = codecs[index]
			if (detached[index]) {
				fields.add(keys[index], null, SyncChanges.detach(value), codec, true)
			} else {
				val encoded = FieldNetwork.encode(codec, value, GTRegistries.builtinRegistry())
				fields.add(keys[index], null, encoded, null, true)
			}
		}
		return SyncFieldData(fields)
	}

	fun invoke(instance: Any?, sender: RPCSender, fields: SyncFieldData) {
		val registries = GTRegistries.builtinRegistry()
		val values = Array(codecs.size) { index ->
			val bytes = requireNotNull(fields.network?.get(keys[index])?.orElse(null)) { "Missing RPC argument $index for $method" }
			FieldNetwork.decode(codecs[index], bytes, registries)
		}
		method.invoke(instance, *(if (hasSender) arrayOf(sender, *values) else values))
	}

	companion object {
		private val CACHE = object : ClassValue<Map<String, RPCMethodMeta>>() {
			override fun computeValue(type: Class<*>): Map<String, RPCMethodMeta> {
				val methods = Object2ObjectOpenHashMap<String, RPCMethodMeta>()
				type.superclass?.let { methods.putAll(get(it)) }
				for (contract in type.interfaces) methods.putAll(get(contract))
				for (method in type.declaredMethods) {
					if (!Modifier.isStatic(method.modifiers) && method.isAnnotationPresent(RPCMethod::class.java)) methods[method.name] = RPCMethodMeta(method)
				}
				return methods
			}
		}

		@JvmStatic
		fun getMethods(type: Class<*>): Map<String, RPCMethodMeta> = CACHE.get(type)
	}
}
