package com.modularmc.gtpm.common.network.packets

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.rpc.ManagedRPC
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.common.team.machine.canSendToBlock

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.entity.BlockEntity
import net.neoforged.neoforge.network.handling.IPayloadContext

/** LDLib2-style bidirectional block holder transport; nested receivers belong to its root storage. */
class PacketRPCBlockEntity(private val pos: BlockPos, private val blockEntityType: ResourceLocation, private val data: ManagedRPC) : CustomPacketPayload {
	constructor(block: BlockEntity, data: ManagedRPC) : this(block.blockPos, requireNotNull(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(block.type)), data)

	private constructor(buffer: RegistryFriendlyByteBuf) : this(buffer.readBlockPos(), buffer.readResourceLocation(), ManagedRPC(buffer))

	private fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeBlockPos(pos)
		buffer.writeResourceLocation(blockEntityType)
		data.write(buffer)
	}

	fun execute(context: IPayloadContext) {
		val player = context.player()
		val level = player.level()
		if (!level.isLoaded(pos)) return
		val block = level.getBlockEntity(pos) ?: return
		if (BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(block.type) != blockEntityType || block !is ISyncManaged) return
		if (player is ServerPlayer && block is MetaMachine && !canSendToBlock(player, pos, data)) return
		block.handleRPCPacket(if (player is ServerPlayer) RPCSender.ofRemote(player) else RPCSender.ofServer(), data)
	}

	override fun type(): Type<PacketRPCBlockEntity> = TYPE

	companion object {
		@JvmField val TYPE = Type<PacketRPCBlockEntity>(GTPM.id("rpc_block_entity"))

		@JvmField val CODEC: StreamCodec<RegistryFriendlyByteBuf, PacketRPCBlockEntity> = StreamCodec.ofMember(PacketRPCBlockEntity::encode, ::PacketRPCBlockEntity)
	}
}
