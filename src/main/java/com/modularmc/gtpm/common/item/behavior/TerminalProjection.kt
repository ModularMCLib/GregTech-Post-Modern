package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.multiblock.BatchExecutor
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchResult
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchStatus
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.ConstructionBounds
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacket
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.common.network.ConstructionAudience
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Rotation
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

internal val ResolvedStructure.fingerprintValue get() = fingerprint.toULong(16).toLong()

/** The menu authorizes the geometry. Subsequent client input can only move that footprint and report a preview color. */
@EventBusSubscriber(modid = GTPM.MOD_ID)
internal object TerminalProjection {
	private val sessions = Reference2ObjectOpenHashMap<ServerPlayer, Projection>()

	private class Projection(player: ServerPlayer, val stack: ItemStack, preview: ResolvedStructure, val fixed: BlockPos?, selected: Set<String>?) {
		val level: ServerLevel = player.serverLevel()
		val audience = ConstructionAudience(level, player)
		val bounds = ConstructionBounds.of(preview, selected)
		val fingerprint = preview.fingerprintValue
		val patternGeneration = generation()
		var lastUpdate = level.gameTime - 1

		fun held(player: ServerPlayer) = player.terminalHand(stack) != null

		fun valid(player: ServerPlayer) = level === player.level() && !player.hasDisconnected() && player.isAlive && !player.isSpectator &&
			patternGeneration == generation() && level.gameTime - lastUpdate < 40 && !stack.isEmpty &&
			(held(player) || player.inventory.items.any { it === stack })
	}

	fun prepare(player: ServerPlayer, stack: ItemStack, preview: ResolvedStructure, fixed: BlockPos? = null, selected: Set<String>? = null) {
		cancel(player)
		sessions[player] = Projection(player, stack, preview, fixed, selected)
	}

	fun complete(player: ServerPlayer, anchor: BlockPos, plan: BatchPlan, result: BatchResult) {
		if (result.status != BatchStatus.SUCCESS || plan.buildPlans.isEmpty()) return
		// A partial fill may succeed even though some cells were skipped.
		for (merged in plan.mergedCells.values) {
			val cell = merged.representative()
			if (merged.conflict() || (cell.action == CellAction.SKIP && cell.observedState != cell.blockState)) return
		}
		val positions = plan.mergedCells.values.asSequence().filter { it.representative().action != CellAction.IGNORE_ANY }.map { it.relativePos }
		try {
			ConstructionAudience(player.serverLevel()).show(ConstructionBounds.of(positions).at(anchor), ConstructionPhase.COMPLETE)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Could not announce completed structure at {}", anchor, exception)
		}
	}

	fun cancel(player: ServerPlayer) {
		sessions.remove(player)?.audience?.hide()
	}

	@JvmStatic
	@RPCPacket("move_terminal_projection")
	fun move(sender: RPCSender, fingerprint: Long, anchor: BlockPos, rotation: Rotation, phase: ConstructionPhase) {
		val player = sender.asPlayer() ?: return
		val projection = sessions[player] ?: return
		if (projection.fingerprint != fingerprint || !projection.valid(player)) return
		if (phase == ConstructionPhase.COMPLETE) return
		if (projection.fixed != null && (anchor != projection.fixed || rotation != Rotation.NONE || phase != ConstructionPhase.LOCATING)) return
		val level = projection.level
		if (projection.lastUpdate == level.gameTime) return
		projection.lastUpdate = level.gameTime
		// Keep the menu's authorization alive while the terminal is stowed, without showing a frame to others.
		if (!projection.held(player) || anchor.distToCenterSqr(player.position()) > BatchExecutor.PLACEMENT_RANGE_SQUARED || !level.isInWorldBounds(anchor)) {
			projection.audience.hide()
			return
		}
		projection.audience.show(projection.bounds.at(anchor, rotation), phase)
	}

	@JvmStatic
	@RPCPacket("hide_terminal_projection")
	fun hide(sender: RPCSender, fingerprint: Long) {
		val player = sender.asPlayer() ?: return
		if (sessions[player]?.fingerprint == fingerprint) cancel(player)
	}

	@JvmStatic
	@SubscribeEvent
	fun tick(event: ServerTickEvent.Post) {
		if (sessions.isEmpty()) return
		sessions.reference2ObjectEntrySet().removeIf { entry ->
			if (entry.value.level.server !== event.server || entry.value.valid(entry.key)) return@removeIf false
			entry.value.audience.hide()
			true
		}
	}

	@JvmStatic
	@SubscribeEvent
	fun unload(event: LevelEvent.Unload) {
		if (event.level is ServerLevel) sessions.values.removeIf { it.level === event.level }
	}
}
