package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacket
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand

/** A world click has no menu holder. Resolve the current stack on the server. */
@RPCPacket("clear_terminal_binding")
fun clearTerminalBinding(sender: RPCSender, hand: InteractionHand) {
	val player = sender.asPlayer() ?: return
	if (!player.isAlive || player.isSpectator || player.containerMenu !== player.inventoryMenu) return
	val terminal = ItemSyncHolder.create(player.getItemInHand(hand), player.registryAccess()) as? TerminalBehavior ?: return
	terminal.clearBinding(player)
}

/** Sends only the confirmed placement target through the existing managed RPC transport. */
@RPCPacket("place_multiblock")
fun placeMultiblock(sender: RPCSender, anchor: BlockPos, front: Direction, up: Direction, fingerprint: Long) {
	val player = sender.asPlayer() ?: return
	if (!player.isAlive || player.isSpectator || player.containerMenu !== player.inventoryMenu) return
	val behavior = (ItemSyncHolder.create(player.mainHandItem, player.registryAccess()) as? TerminalBehavior)
		?: (ItemSyncHolder.create(player.offhandItem, player.registryAccess()) as? TerminalBehavior)
	behavior?.placeWhole(player, anchor, front, up, fingerprint)
}
