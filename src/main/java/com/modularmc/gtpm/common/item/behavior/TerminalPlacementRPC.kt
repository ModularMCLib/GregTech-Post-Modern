package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacket
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack

internal fun ServerPlayer.terminalHand(stack: ItemStack) = when {
	mainHandItem === stack -> InteractionHand.MAIN_HAND
	offhandItem === stack -> InteractionHand.OFF_HAND
	else -> null
}

private fun RPCSender.worldPlayer() = asPlayer()?.takeIf { it.isAlive && !it.isSpectator && it.containerMenu === it.inventoryMenu }

private fun ServerPlayer.terminal(hand: InteractionHand) = ItemSyncHolder.create(getItemInHand(hand), registryAccess()) as? TerminalBehavior

/** A world click has no menu holder. Resolve the current stack on the server. */
@RPCPacket("clear_terminal_binding")
fun clearTerminalBinding(sender: RPCSender, hand: InteractionHand) {
	val player = sender.worldPlayer() ?: return
	player.terminal(hand)?.clearBinding(player)
}

/** Sends only the confirmed placement target through the existing managed RPC transport. */
@RPCPacket("place_multiblock")
fun placeMultiblock(sender: RPCSender, anchor: BlockPos, front: Direction, up: Direction, fingerprint: Long) {
	val player = sender.worldPlayer() ?: return
	val behavior = player.terminal(InteractionHand.MAIN_HAND) ?: player.terminal(InteractionHand.OFF_HAND)
	behavior?.placeWhole(player, anchor, front, up, fingerprint)
}
