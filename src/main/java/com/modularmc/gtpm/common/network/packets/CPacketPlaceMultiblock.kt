package com.modularmc.gtpm.common.network.packets

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder.Companion.create
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.item.behavior.TerminalBehavior

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.handling.IPayloadContext

/** Confirms a movable whole-structure preview with the orientation chosen by the client. */
class CPacketPlaceMultiblock(private val anchor: BlockPos, private val front: Direction, private val up: Direction, private val fingerprint: Long) : CustomPacketPayload {
	private constructor(buffer: RegistryFriendlyByteBuf) : this(
		buffer.readBlockPos(),
		Direction.from3DDataValue(buffer.readUnsignedByte().toInt()),
		Direction.from3DDataValue(buffer.readUnsignedByte().toInt()),
		buffer.readLong(),
	)

	private fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeBlockPos(anchor)
		buffer.writeByte(front.get3DDataValue())
		buffer.writeByte(up.get3DDataValue())
		buffer.writeLong(fingerprint)
	}

	fun execute(context: IPayloadContext) {
		val player = context.player() as? ServerPlayer ?: return
		val stack = when {
			player.mainHandItem.`is`(GTItems.TERMINAL.get()) -> player.mainHandItem
			player.offhandItem.`is`(GTItems.TERMINAL.get()) -> player.offhandItem
			else -> return
		}
		(create(stack, player.registryAccess()) as? TerminalBehavior)?.placeWhole(player, anchor, front, up, fingerprint)
	}

	override fun type(): Type<CPacketPlaceMultiblock> = TYPE

	companion object {
		@JvmField val TYPE = Type<CPacketPlaceMultiblock>(GTPM.id("place_multiblock"))

		@JvmField val CODEC: StreamCodec<RegistryFriendlyByteBuf, CPacketPlaceMultiblock> =
			StreamCodec.ofMember(CPacketPlaceMultiblock::encode, ::CPacketPlaceMultiblock)
	}
}
