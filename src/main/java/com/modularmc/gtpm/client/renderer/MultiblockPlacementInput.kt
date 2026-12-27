package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM

import net.minecraft.client.Minecraft
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.InputEvent

import com.mojang.blaze3d.platform.InputConstants
import org.lwjgl.glfw.GLFW

/** Owns world input while the terminal's movable placement projection is active. */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = GTPM.MOD_ID, value = [Dist.CLIENT])
object MultiblockPlacementInput {
	@JvmStatic
	@SubscribeEvent
	fun onMouseButton(event: InputEvent.MouseButton.Pre) {
		if (!MultiblockInWorldRenderer.placementActive() || event.action != InputConstants.PRESS) return
		val client = Minecraft.getInstance()
		if (client.screen != null) return
		when (event.button) {
			GLFW.GLFW_MOUSE_BUTTON_LEFT -> {
				if (event.modifiers and GLFW.GLFW_MOD_SHIFT != 0 || client.options.keyShift.isDown) {
					MultiblockInWorldRenderer.cancelPlacement()
				} else if (MultiblockInWorldRenderer.placementMenuOpen()) {
					val (x, y) = mousePosition()
					MultiblockInWorldRenderer.handlePlacementMenuClick(x, y)
				} else {
					MultiblockInWorldRenderer.confirmPlacement()
				}
			}

			GLFW.GLFW_MOUSE_BUTTON_RIGHT -> MultiblockInWorldRenderer.togglePlacementMenu()

			else -> return
		}
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onScroll(event: InputEvent.MouseScrollingEvent) {
		if (!MultiblockInWorldRenderer.placementActive()) return
		val delta = event.scrollDeltaY.toInt()
		if (delta == 0) return
		MultiblockInWorldRenderer.scrollPlacement(delta, Minecraft.getInstance().options.keyShift.isDown)
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onKey(event: InputEvent.Key) {
		if (!MultiblockInWorldRenderer.placementActive() || event.action != InputConstants.PRESS) return
		when (event.key) {
			GLFW.GLFW_KEY_ESCAPE -> if (MultiblockInWorldRenderer.placementMenuOpen()) {
				MultiblockInWorldRenderer.closePlacementMenu()
			} else {
				MultiblockInWorldRenderer.cancelPlacement()
			}

			GLFW.GLFW_KEY_R -> MultiblockInWorldRenderer.rotatePlacement(!Minecraft.getInstance().options.keyShift.isDown)
		}
	}

	private fun mousePosition(): IntArray {
		val client = Minecraft.getInstance()
		val window = client.window
		return intArrayOf(
			(client.mouseHandler.xpos() * window.guiScaledWidth / window.width).toInt(),
			(client.mouseHandler.ypos() * window.guiScaledHeight / window.height).toInt(),
		)
	}
}
