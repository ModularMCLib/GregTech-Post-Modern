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
		if (!MultiblockInWorldPreviewRenderer.placementActive() || event.action != InputConstants.PRESS) return
		when (event.button) {
			GLFW.GLFW_MOUSE_BUTTON_LEFT -> MultiblockInWorldPreviewRenderer.confirmPlacement()
			GLFW.GLFW_MOUSE_BUTTON_RIGHT -> MultiblockInWorldPreviewRenderer.cancelPlacement()
			else -> return
		}
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onScroll(event: InputEvent.MouseScrollingEvent) {
		if (!MultiblockInWorldPreviewRenderer.placementActive()) return
		val delta = event.scrollDeltaY.toInt()
		if (delta == 0) return
		MultiblockInWorldPreviewRenderer.scrollPlacement(delta, Minecraft.getInstance().options.keyShift.isDown)
		event.setCanceled(true)
	}

	@JvmStatic
	@SubscribeEvent
	fun onKey(event: InputEvent.Key) {
		if (!MultiblockInWorldPreviewRenderer.placementActive() || event.action != InputConstants.PRESS) return
		if (event.key == GLFW.GLFW_KEY_ESCAPE) MultiblockInWorldPreviewRenderer.cancelPlacement()
	}
}
