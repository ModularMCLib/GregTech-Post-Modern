package com.modularmc.gtpm.api.sync_system.rpc

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.common.network.MachineSyncBatch
import com.modularmc.gtpm.common.network.packets.PacketRPCPacket

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.ChunkPos
import net.neoforged.fml.ModList
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.network.PacketDistributor

import java.lang.annotation.ElementType
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap

/** Global static RPC API matching LDLib2; handlers live on the actual classes declaring the operation. */
object RPCPacketDistributor {
	private val packets = ConcurrentHashMap<String, RPCMethodMeta>()

	@JvmStatic
	fun init() {
		val classes = HashSet<String>()
		for (file in ModList.get().modFiles) {
			for (annotation in file.file.scanResult.getAnnotatedBy(RPCPacket::class.java, ElementType.METHOD)) {
				val modId = annotation.annotationData()["modId"] as? String ?: ""
				if (modId.isEmpty() || ModList.get().isLoaded(modId)) classes.add(annotation.clazz().className)
			}
		}
		for (name in classes) {
			try {
				register(Class.forName(name))
			} catch (exception: ReflectiveOperationException) {
				throw IllegalStateException("Cannot discover RPC methods in $name", exception)
			}
		}
	}

	@JvmStatic
	fun register(type: Class<*>) {
		for (method in type.declaredMethods) {
			val annotation = method.getAnnotation(RPCPacket::class.java) ?: continue
			if (annotation.modId.isNotEmpty() && !ModList.get().isLoaded(annotation.modId)) continue
			require(Modifier.isStatic(method.modifiers)) { "@RPCPacket requires a static method: $method" }
			registerPacket(annotation.value, RPCMethodMeta(method))
		}
	}

	@JvmStatic
	fun registerPacket(packetID: String, handler: RPCMethodMeta) {
		require(packets.putIfAbsent(packetID, handler) == null) { "Duplicate RPC packet: $packetID" }
	}

	@JvmStatic
	fun getPacketHandler(packetID: String): RPCMethodMeta? = packets[packetID]

	@JvmStatic
	fun rpcToServer(packetID: String, vararg args: Any) = ClientPacketDistributor.sendToServer(packet(packetID, args))

	@JvmStatic
	fun rpcToPlayer(player: ServerPlayer, packetID: String, vararg args: Any) = PacketDistributor.sendToPlayer(player, packet(packetID, args))

	@JvmStatic
	fun rpcToAllPlayers(packetID: String, vararg args: Any) = PacketDistributor.sendToAllPlayers(packet(packetID, args))

	@JvmStatic
	fun rpcToTracking(level: ServerLevel, chunkPos: ChunkPos, packetID: String, vararg args: Any) = PacketDistributor.sendToPlayersTrackingChunk(level, chunkPos, packet(packetID, args))

	@JvmStatic
	fun sendCoverFields(player: ServerPlayer, id: String, vararg args: Any) = MachineSyncBatch.enqueueCoverFields(player, packet(id, args))

	private fun packet(id: String, args: Array<out Any>): PacketRPCPacket = PacketRPCPacket(id, packets.getValue(id).arguments(args))

	internal fun handle(id: String, sender: RPCSender, data: SyncFieldData) {
		try {
			packets.getValue(id).invoke(null, sender, data)
		} catch (exception: Exception) {
			GTPM.LOGGER.error("RPC packet {} from {} failed", id, sender, exception)
		}
	}
}
