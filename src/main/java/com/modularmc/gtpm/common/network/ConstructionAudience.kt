package com.modularmc.gtpm.common.network

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacket
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacketDistributor.rpcToPlayer
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.client.renderer.preview.ConstructionOverlays

import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.AABB

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet

import java.util.UUID

/** Broadcast a frame, never a material list or a per-block payload. Distance is measured to the nearest face. */
internal class ConstructionAudience(private val level: ServerLevel, private val localPreview: ServerPlayer? = null) {
	private val id = UUID.randomUUID()
	private val viewers = ReferenceOpenHashSet<ServerPlayer>()
	private val dimension = level.dimension().location()

	fun show(box: AABB, phase: ConstructionPhase, progress: Float = 0f) {
		val low = BlockPos.containing(box.minX, box.minY, box.minZ)
		val high = BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1)
		viewers.removeIf { player ->
			when {
				player.hasDisconnected() || player.level() !== level -> true

				box.distanceToSqr(player.position()) <= RANGE_SQUARED -> false

				else -> {
					rpcToPlayer(player, HIDE, dimension, id)
					true
				}
			}
		}
		for (player in level.players()) {
			if (player === localPreview || box.distanceToSqr(player.position()) > RANGE_SQUARED) continue
			viewers.add(player)
			rpcToPlayer(player, SHOW, dimension, id, low, high, phase, progress)
		}
	}

	fun hide() {
		for (player in viewers) {
			if (!player.hasDisconnected() && player.level() === level) rpcToPlayer(player, HIDE, dimension, id)
		}
		viewers.clear()
	}
}

private const val RANGE_SQUARED = 64.0 * 64.0
private const val SHOW = "construction_frame"
private const val HIDE = "remove_construction_frame"

@RPCPacket(SHOW)
private fun showFrame(sender: RPCSender, dimension: ResourceLocation, id: UUID, low: BlockPos, high: BlockPos, phase: ConstructionPhase, progress: Float) {
	if (sender.isServer()) {
		GTPM.runOnClient { Runnable { ConstructionOverlays.update(dimension, id, AABB.encapsulatingFullBlocks(low, high), phase, progress) } }
	}
}

@RPCPacket(HIDE)
private fun hideFrame(sender: RPCSender, dimension: ResourceLocation, id: UUID) {
	if (sender.isServer()) GTPM.runOnClient { Runnable { ConstructionOverlays.remove(dimension, id) } }
}
