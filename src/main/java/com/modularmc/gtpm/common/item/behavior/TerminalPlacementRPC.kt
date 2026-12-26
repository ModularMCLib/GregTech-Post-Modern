package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacket
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction

/** Sends only the confirmed placement target through the existing managed RPC transport. */
@RPCPacket("place_multiblock")
fun placeMultiblock(sender: RPCSender, anchor: BlockPos, front: Direction, up: Direction, fingerprint: Long) {
	val player = sender.asPlayer() ?: return
	val behavior = (ItemSyncHolder.create(player.mainHandItem, player.registryAccess()) as? TerminalBehavior)
		?: (ItemSyncHolder.create(player.offhandItem, player.registryAccess()) as? TerminalBehavior)
	behavior?.placeWhole(player, anchor, front, up, fingerprint)
}
