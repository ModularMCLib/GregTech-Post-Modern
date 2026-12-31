package com.modularmc.gtpm.client.renderer.preview

import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase.*

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import org.joml.Matrix4f

import kotlin.math.abs
import kotlin.math.roundToInt

/** The four walls share one vertical layout, including at the corners of non-square footprints. */
@OnlyIn(Dist.CLIENT)
internal object ConstructionFrame {
	private const val BLACK = 0x111519
	private val yellow = Ink(0xffcd20, 0xffe33e, 0xa9610b)
	private val green = Ink(0x48ef8b, 0x83ffad, 0x087d50)
	private val red = Ink(0xff4137, 0xff7769, 0xa2191a)
	private val labels = ConstructionPhase.entries.map { Component.translatable("gtpm.multiblock.construction.${it.name.lowercase()}").withStyle(ChatFormatting.BOLD) }

	private class Ink(val band: Int, val light: Int, val shade: Int)

	fun draw(pose: PoseStack, eye: Vec3, bounds: AABB, phase: ConstructionPhase, progress: Float = 0f, opacity: Float = 1f) {
		val alpha = (opacity * 255).roundToInt()
		// Font treats a missing alpha byte as opaque.
		if (alpha < 4) return
		val ink = when (phase) {
			BLOCKED -> red
			CLEAR, COMPLETE -> green
			else -> yellow
		}
		val band = if (phase == CLEAR) yellow.band else ink.band
		val tint = ink.light
		val color = tint or (alpha shl 24)
		val shade = ink.shade or (alpha shl 24)
		val showProgress = phase == BUILDING || phase == COMPLETE
		val buffers = Minecraft.getInstance().renderBuffers().bufferSource()
		val box = bounds.inflate(0.015).move(-eye.x, -eye.y, -eye.z)
		val center = box.center
		val x = box.xsize.toFloat()
		val z = box.zsize.toFloat()
		val height = box.ysize.toFloat()
		val size = minOf(x * 0.8f, z * 0.8f, height * 1.27f)
		val rise = if (showProgress) size * 0.019f else 0f
		val font = Minecraft.getInstance().font
		val label = labels[phase.ordinal]
		val labelWidth = font.width(label)
		val scale = minOf(size * 0.78f / labelWidth, size * 0.16f / font.lineHeight)
		val marker = minOf(size * 0.445f, labelWidth * scale / 2 + size * 0.066f)
		val inside = box.contains(Vec3.ZERO)
		val lines = buffers.getBuffer(RenderType.lines())
		LevelRenderer.renderLineBox(pose, lines, box, (tint shr 16) / 255f, (tint shr 8 and 255) / 255f, (tint and 255) / 255f, opacity)
		buffers.endBatch(RenderType.lines())

		fun wall(px: Double, pz: Double, angle: Float, width: Float) {
			pose.pushPose()
			try {
				pose.translate(px, center.y, pz)
				pose.mulPose(Axis.YP.rotationDegrees(if (inside) angle + 180f else angle))
				val quads = buffers.getBuffer(RenderType.debugQuads())
				val matrix = pose.last().pose()
				val half = width / 2
				val edge = minOf(0.055f, size * 0.006f)
				for (side in -1..1 step 2) {
					val y = side * size * 0.168f
					val top = side * height / 2
					val end = side * half
					strip(matrix, quads, half, y, size * 0.052f, band, alpha, phase == COMPLETE)
					rect(matrix, quads, -half, top, half, top - side * edge, color)
					rect(matrix, quads, end, -height / 2, end - side * edge, height / 2, color)
					// Short corner brackets and block divisions stay entirely on the walls.
					val inset = side * edge * 2.3f
					rect(matrix, quads, end, top, end * 0.835f, top - inset, color)
					rect(matrix, quads, end, top, end - inset, top * 0.835f, color)
					rect(matrix, quads, -end, top, -end * 0.835f, top - inset, color)
					rect(matrix, quads, -end, top, -end + inset, top * 0.835f, color)
					val divisions = width.roundToInt().coerceIn(1, 32)
					for (i in 1 until divisions) {
						val at = width * i / divisions - half
						rect(matrix, quads, at - edge / 3, top, at + edge / 3, top - side * size * (if (i % 4 == 0) 0.036f else 0.02f), color)
					}
					chevron(matrix, quads, side * marker, rise, side * size * 0.018f, color)
					chevron(matrix, quads, side * (marker + size * 0.032f), rise, side * size * 0.018f, tint or ((alpha * 3 / 5) shl 24))
				}
				if (showProgress) {
					val reach = size * 0.303f
					val gap = reach * (1 - progress)
					val y = -size * 0.097f
					val thickness = size * 0.007f
					rect(matrix, quads, -reach, y - thickness, -gap, y + thickness, color)
					rect(matrix, quads, gap, y - thickness, reach, y + thickness, color)
					rect(matrix, quads, -gap, y - thickness / 2, gap, y + thickness / 2, ink.shade or ((alpha * 2 / 3) shl 24))
					if (phase == BUILDING) {
						chevron(matrix, quads, -gap, y, -size * 0.01f, color)
						chevron(matrix, quads, gap, y, size * 0.01f, color)
					}
				}
				buffers.endBatch(RenderType.debugQuads())
				pose.translate(0f, rise, 0.002f)
				pose.scale(scale, -scale, scale)
				text(pose, buffers, font, label, labelWidth, color, shade)
			} finally {
				pose.popPose()
			}
		}
		if (inside || box.maxZ <= 0) wall(center.x, box.maxZ, 0f, x)
		if (inside || box.minZ >= 0) wall(center.x, box.minZ, 180f, x)
		if (inside || box.maxX <= 0) wall(box.maxX, center.z, 90f, z)
		if (inside || box.minX >= 0) wall(box.minX, center.z, -90f, z)
		buffers.endLastBatch()
	}

	private fun text(pose: PoseStack, buffers: MultiBufferSource, font: Font, label: Component, width: Int, color: Int, shade: Int) {
		// A narrow, hue-matched outline leaves the gaps between strokes transparent.
		fun glyphs(dx: Float, dy: Float, argb: Int) {
			font.drawInBatch(label, dx - width * 0.5f, dy - font.lineHeight * 0.5f, argb, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT)
		}
		glyphs(-0.32f, 0f, shade)
		glyphs(0.32f, 0f, shade)
		glyphs(0f, -0.32f, shade)
		glyphs(0f, 0.32f, shade)
		pose.translate(0f, 0f, 0.02f)
		glyphs(0f, 0f, color)
	}

	private fun chevron(matrix: Matrix4f, quads: VertexConsumer, tip: Float, y: Float, step: Float, color: Int) {
		for (side in -1..1 step 2) {
			val end = y + side * abs(step) * 1.65f
			quads.addVertex(matrix, tip, y, 0f).setColor(color)
			quads.addVertex(matrix, tip + step, end, 0f).setColor(color)
			quads.addVertex(matrix, tip + 2 * step, end, 0f).setColor(color)
			quads.addVertex(matrix, tip + step, y, 0f).setColor(color)
		}
	}

	/** Clip both ends of each slanted segment to the wall. A completed strip is one solid green quad. */
	private fun strip(matrix: Matrix4f, quads: VertexConsumer, half: Float, y: Float, height: Float, color: Int, alpha: Int, solid: Boolean) {
		val high = y + height / 2
		val low = y - height / 2
		val opaque = alpha shl 24
		if (solid) return rect(matrix, quads, -half, low, half, high, color or opaque)
		val stripes = (half * 2 / height).roundToInt().coerceIn(8, 128)
		val step = half * 2 / stripes
		var top = -half
		var bottom = -half
		for (i in 1..stripes + 1) {
			val nextTop = minOf(half, i * step - half)
			val nextBottom = minOf(half, (i - 0.72f) * step - half)
			val ink = (if (i % 2 == 0) BLACK else color) or opaque
			quads.addVertex(matrix, top, high, 0f).setColor(ink)
			quads.addVertex(matrix, bottom, low, 0f).setColor(ink)
			quads.addVertex(matrix, nextBottom, low, 0f).setColor(ink)
			quads.addVertex(matrix, nextTop, high, 0f).setColor(ink)
			top = nextTop
			bottom = nextBottom
		}
	}

	private fun rect(matrix: Matrix4f, quads: VertexConsumer, left: Float, low: Float, right: Float, high: Float, color: Int) {
		quads.addVertex(matrix, left, low, 0f).setColor(color)
		quads.addVertex(matrix, left, high, 0f).setColor(color)
		quads.addVertex(matrix, right, high, 0f).setColor(color)
		quads.addVertex(matrix, right, low, 0f).setColor(color)
	}
}
