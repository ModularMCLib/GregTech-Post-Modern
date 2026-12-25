package com.modularmc.gtpm.api.sync_system.rpc

import com.modularmc.gtpm.api.sync_system.SyncFieldData

import net.minecraft.network.FriendlyByteBuf

/** The game thread resolves the target. The network thread only handles routing and the argument batch. */
class ManagedRPC(val index: Int, val name: String, val arguments: SyncFieldData) {
	constructor(buffer: FriendlyByteBuf) : this(buffer.readVarInt(), buffer.readUtf(), SyncFieldData.fromBytes(buffer.readByteArray()))

	fun write(buffer: FriendlyByteBuf) {
		buffer.writeVarInt(index)
		buffer.writeUtf(name)
		buffer.writeByteArray(arguments.toBytes())
	}
}
