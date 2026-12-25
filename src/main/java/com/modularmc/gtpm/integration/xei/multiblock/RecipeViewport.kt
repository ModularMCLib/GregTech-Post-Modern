package com.modularmc.gtpm.integration.xei.multiblock

import com.modularmc.gtpm.api.gui.widget.PatternPreviewWidget

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI
import org.joml.Matrix4f
import org.joml.Vector2f
import org.joml.Vector3f

/** Both recipe viewers draw locally. LDLib dispatches hover and drag events in screen coordinates. */
internal class RecipeViewport(private val ui: ModularUI) {
	private val localToScreen = Matrix4f()
	private val point = Vector3f()

	fun inverse(): Matrix4f = localToScreen.invert(Matrix4f())

	fun position(x: Float, y: Float): Vector2f {
		localToScreen.transformPosition(point.set(x, y, 0f))
		return Vector2f(point.x, point.y)
	}

	fun direction(x: Float, y: Float): Vector2f {
		localToScreen.transformDirection(point.set(x, y, 0f))
		return Vector2f(point.x, point.y)
	}

	fun draw(graphics: GuiGraphics, x: Float, y: Float, partialTick: Float) {
		graphics.flush()
		localToScreen.set(graphics.pose().last().pose())
		val mouse = position(x, y)
		ui.widget.render(graphics, Math.round(mouse.x), Math.round(mouse.y), partialTick)
		ui.widget.mouseMoved(mouse.x.toDouble(), mouse.y.toDouble())
	}

	companion object {
		val width get() = minOf(PatternPreviewWidget.WIDTH, Minecraft.getInstance().window.guiScaledWidth - 24)
		val height get() = minOf(PatternPreviewWidget.HEIGHT, Minecraft.getInstance().window.guiScaledHeight - 96)
	}
}
