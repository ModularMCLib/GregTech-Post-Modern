package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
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
		if (!MultiblockInWorldRenderer.placementActive() || Minecraft.getInstance().screen != null || event.scrollDeltaY == 0.0) return
		MultiblockInWorldRenderer.scrollPlacement(event.scrollDeltaY, Screen.hasShiftDown(), Screen.hasControlDown())
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onKey(event: InputEvent.Key) {
		if (!MultiblockInWorldRenderer.placementActive() || event.action != InputConstants.PRESS) return
		val screen = Minecraft.getInstance().screen
		when (event.key) {
			GLFW.GLFW_KEY_ESCAPE -> if (screen == null || screen is PauseScreen) MultiblockInWorldRenderer.cancelPlacement()
			GLFW.GLFW_KEY_R -> if (screen == null) MultiblockInWorldRenderer.rotatePlacement(if (Screen.hasShiftDown()) -1 else 1)
		}
	}
}
