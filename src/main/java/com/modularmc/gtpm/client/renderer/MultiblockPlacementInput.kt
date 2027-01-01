package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacketDistributor
import com.modularmc.gtpm.common.data.GTItems

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.InteractionHand
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.InputEvent

import com.mojang.blaze3d.platform.InputConstants
import org.lwjgl.glfw.GLFW

/** A pinned placement only takes controls while the player holds the terminal. */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = GTPM.MOD_ID, value = [Dist.CLIENT])
object MultiblockPlacementInput {
	private fun holdingTerminal() = Minecraft.getInstance().player?.isHolding(GTItems.TERMINAL.get()) == true

	@JvmStatic
	@SubscribeEvent
	fun onMouseButton(event: InputEvent.MouseButton.Pre) {
		if (event.action != InputConstants.PRESS) return
		val client = Minecraft.getInstance()
		if (client.screen != null) return
		val player = client.player ?: return
		if (!player.isAlive || player.isSpectator) return
		val shift = event.modifiers and GLFW.GLFW_MOD_SHIFT != 0 || client.options.keyShift.isDown
		if (!MultiblockInWorldRenderer.placementActive()) {
			if (!shift || event.button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return
			val hand = when {
				player.mainHandItem.`is`(GTItems.TERMINAL.get()) -> InteractionHand.MAIN_HAND
				player.mainHandItem.isEmpty && player.offhandItem.`is`(GTItems.TERMINAL.get()) -> InteractionHand.OFF_HAND
				else -> return
			}
			RPCPacketDistributor.rpcToServer("clear_terminal_binding", hand)
			MultiblockInWorldRenderer.cleanPreview()
			event.setCanceled(true)
			return
		}
		if (!holdingTerminal()) return
		when (event.button) {
			GLFW.GLFW_MOUSE_BUTTON_LEFT -> {
				if (shift) {
					MultiblockInWorldRenderer.cancelPlacement()
				} else {
					MultiblockInWorldRenderer.lockPlacement(true)
				}
			}

			GLFW.GLFW_MOUSE_BUTTON_RIGHT -> MultiblockInWorldRenderer.lockPlacement(false)

			GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> MultiblockInWorldRenderer.confirmPlacement()

			else -> return
		}
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onScroll(event: InputEvent.MouseScrollingEvent) {
		if (!MultiblockInWorldRenderer.placementActive() || Minecraft.getInstance().screen != null || event.scrollDeltaY == 0.0 || !holdingTerminal()) return
		if (MultiblockInWorldRenderer.scrollPlacement(event.scrollDeltaY, Screen.hasShiftDown(), Screen.hasControlDown())) event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onKey(event: InputEvent.Key) {
		if (!MultiblockInWorldRenderer.placementActive() || event.action != InputConstants.PRESS || !holdingTerminal()) return
		val screen = Minecraft.getInstance().screen
		when (event.key) {
			GLFW.GLFW_KEY_ESCAPE -> if (screen == null || screen is PauseScreen) MultiblockInWorldRenderer.cancelPlacement()
			GLFW.GLFW_KEY_R -> if (screen == null) MultiblockInWorldRenderer.rotatePlacement(if (Screen.hasShiftDown()) -1 else 1)
		}
	}
}
