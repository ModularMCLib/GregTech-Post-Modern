package com.modularmc.gtpm.integration.xei.multiblock

import com.lowdragmc.lowdraglib2.gui.ui.ModularUIClientAccess
import com.modularmc.gtpm.api.gui.widget.PatternPreviewWidget

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI
import org.joml.Matrix3x2f
import org.joml.Vector2f

/** Both recipe viewers draw locally. LDLib dispatches hover and drag events in screen coordinates. */
internal class RecipeViewport(private val ui: ModularUI) {
	private val localToScreen = Matrix3x2f()

	fun inverse(): Matrix3x2f = localToScreen.invert(Matrix3x2f())

	fun position(x: Float, y: Float): Vector2f = localToScreen.transformPosition(Vector2f(x, y))

	fun direction(x: Float, y: Float): Vector2f = localToScreen.transformDirection(Vector2f(x, y))

	fun draw(graphics: GuiGraphicsExtractor, x: Float, y: Float, partialTick: Float) {
		localToScreen.set(graphics.pose())
		val widget = ModularUIClientAccess.getWidget(ui)
		val mouse = position(x, y)
		widget.extractRenderState(graphics, Math.round(mouse.x), Math.round(mouse.y), partialTick)
		widget.mouseMoved(mouse.x.toDouble(), mouse.y.toDouble())
	}

	companion object {
		val width get() = minOf(PatternPreviewWidget.WIDTH, Minecraft.getInstance().window.guiScaledWidth - 24)
		val height get() = minOf(PatternPreviewWidget.HEIGHT, Minecraft.getInstance().window.guiScaledHeight - 96)
	}
}
