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

import com.modularmc.gtpm.client.renderer.MultiblockInWorldRenderer as Renderer

/** A pinned placement only takes controls while the player holds the terminal. */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = GTPM.MOD_ID, value = [Dist.CLIENT])
object MultiblockPlacementInput {
	private fun controlsPlacement() = Renderer.placementActive() && Minecraft.getInstance().player?.isHolding(GTItems.TERMINAL.get()) == true

	@JvmStatic
	@SubscribeEvent
	fun onMouseButton(event: InputEvent.MouseButton.Pre) {
		if (event.action != InputConstants.PRESS) return
		val client = Minecraft.getInstance()
		if (client.screen != null) return
		val player = client.player ?: return
		if (!player.isAlive || player.isSpectator) return
		val shift = event.modifiers and GLFW.GLFW_MOD_SHIFT != 0 || client.options.keyShift.isDown
		if (!Renderer.placementActive()) {
			if (!shift || event.button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return
			val hand = when {
				player.mainHandItem.`is`(GTItems.TERMINAL.get()) -> InteractionHand.MAIN_HAND
				player.mainHandItem.isEmpty && player.offhandItem.`is`(GTItems.TERMINAL.get()) -> InteractionHand.OFF_HAND
				else -> return
			}
			RPCPacketDistributor.rpcToServer("clear_terminal_binding", hand)
			Renderer.cleanPreview()
		} else {
			if (!player.isHolding(GTItems.TERMINAL.get())) return
			when (event.button) {
				GLFW.GLFW_MOUSE_BUTTON_LEFT -> if (shift) Renderer.cleanPreview() else Renderer.lockPlacement(true)
				GLFW.GLFW_MOUSE_BUTTON_RIGHT -> Renderer.lockPlacement(false)
				GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> Renderer.confirmPlacement()
				else -> return
			}
		}
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onScroll(event: InputEvent.MouseScrollingEvent) {
		if (event.scrollDeltaY == 0.0 || Minecraft.getInstance().screen != null || !controlsPlacement()) return
		if (Renderer.scrollPlacement(event.scrollDeltaY, Screen.hasShiftDown(), Screen.hasControlDown())) event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onKey(event: InputEvent.Key) {
		if (event.action != InputConstants.PRESS || !controlsPlacement()) return
		val screen = Minecraft.getInstance().screen
		when (event.key) {
			GLFW.GLFW_KEY_ESCAPE -> if (screen == null || screen is PauseScreen) Renderer.cleanPreview()
			GLFW.GLFW_KEY_R -> if (screen == null) Renderer.rotatePlacement(if (Screen.hasShiftDown()) -1 else 1)
		}
	}
}
