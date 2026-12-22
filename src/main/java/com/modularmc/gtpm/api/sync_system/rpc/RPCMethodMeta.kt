package com.modularmc.gtpm.api.sync_system.rpc

import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.SyncFieldData

import net.minecraft.network.RegistryFriendlyByteBuf

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Cached communication schema. No managed instance is retained by class metadata. */
class RPCMethodMeta(private val method: Method) {
	private val hasSender = method.parameterTypes.firstOrNull() == RPCSender::class.java
	private val argumentTypes = method.genericParameterTypes.drop(if (hasSender) 1 else 0)
	private val keys = Array(argumentTypes.size) { SyncFieldData.key(it.toString()) }
	private val codecs by lazy(LazyThreadSafetyMode.PUBLICATION) {
		argumentTypes.map { type -> FieldCodecs.getTyped<Any>(type) ?: error("No RPC codec for $type in $method") }
	}

	init {
		method.trySetAccessible()
	}

	fun serializeArgs(buffer: RegistryFriendlyByteBuf, args: Array<out Any>) {
		val fields = SyncFieldData.builder()
		for (index in codecs.indices) fields.put(keys[index], codecs[index], args[index], buffer.registryAccess())
		buffer.writeByteArray(fields.build().toBytes())
	}

	fun invoke(instance: Any?, sender: RPCSender, buffer: RegistryFriendlyByteBuf) {
		val fields = SyncFieldData.fromBytes(buffer.readByteArray())
		val values = Array(codecs.size) { fields.read(keys[it], codecs[it], buffer.registryAccess()) }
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
