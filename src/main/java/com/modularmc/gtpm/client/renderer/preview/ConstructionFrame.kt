package com.modularmc.gtpm.client.renderer.preview

import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase.*

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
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

	fun draw(pose: PoseStack, eye: Vec3, bounds: AABB, phase: ConstructionPhase, opacity: Float = 1f) {
		val alpha = (opacity * 255).roundToInt()
		// Font treats a missing alpha byte as opaque.
		if (alpha < 4) return
		val ink = when (phase) {
			BLOCKED -> red
			CLEAR, COMPLETE -> green
			LOCATING -> yellow
		}
		val band = ink.band
		val tint = ink.light
		val color = tint or (alpha shl 24)
		val shade = ink.shade or (alpha shl 24)
		val buffers = Minecraft.getInstance().renderBuffers().bufferSource()
		val box = bounds.inflate(0.015).move(-eye.x, -eye.y, -eye.z)
		val center = box.center
		val x = box.xsize.toFloat()
		val z = box.zsize.toFloat()
		val height = box.ysize.toFloat()
		val size = minOf(x * 0.8f, z * 0.8f, height * 1.27f)
		val font = Minecraft.getInstance().font
		val label = labels[phase.ordinal]
		val labelWidth = font.width(label)
		val scale = minOf(size * 0.78f / labelWidth, size * 0.16f / font.lineHeight)
		val marker = minOf(size * 0.445f, labelWidth * scale / 2 + size * 0.066f)
		val inside = box.contains(Vec3.ZERO)
		val tape = minOf(0.28f, size * 0.058f)

		// The horizontal strips own the corners. Stop the vertical tape short to avoid overlapping stripes.
		fun border(quads: VertexConsumer, width: Float, height: Float, tapeAlpha: Int) {
			fun pair(half: Float, offset: Float) {
				val matrix = pose.last().pose()
				for (side in -1..1 step 2) strip(matrix, quads, half, side * offset, tape, band, tapeAlpha, phase == COMPLETE)
			}
			pair(width / 2, (height - tape) / 2)
			pose.pushPose()
			try {
				pose.mulPose(Axis.ZP.rotationDegrees(90f))
				pair(height / 2 - tape, (width - tape) / 2)
			} finally {
				pose.popPose()
			}
		}

		fun wall(px: Double, pz: Double, angle: Float, width: Float, facing: Boolean) {
			pose.pushPose()
			try {
				pose.translate(px, center.y, pz)
				pose.mulPose(Axis.YP.rotationDegrees(if (inside) angle + 180f else angle))
				val quads = buffers.getBuffer(RenderType.debugQuads())
				// Observers see an empty frame, so keep the far edges visible without repeating the label.
				if (!inside && !facing) return border(quads, width, height, alpha / 2)
				border(quads, width, height, alpha)
				val matrix = pose.last().pose()
				val half = width / 2
				for (side in -1..1 step 2) {
					val y = side * size * 0.168f
					strip(matrix, quads, half, y, size * 0.052f, band, alpha, phase == COMPLETE)
					chevron(matrix, quads, side * marker, 0f, side * size * 0.018f, color)
					chevron(matrix, quads, side * (marker + size * 0.032f), 0f, side * size * 0.018f, tint or ((alpha * 3 / 5) shl 24))
				}
				buffers.endBatch(RenderType.debugQuads())
				pose.translate(0f, 0f, 0.002f)
				pose.scale(scale, -scale, scale)
				text(pose, buffers, font, label, labelWidth, color, shade)
			} finally {
				pose.popPose()
			}
		}
		fun cap(y: Double) {
			pose.pushPose()
			try {
				pose.translate(center.x, y, center.z)
				pose.mulPose(Axis.XP.rotationDegrees(90f))
				border(buffers.getBuffer(RenderType.debugQuads()), x, z, alpha)
			} finally {
				pose.popPose()
			}
		}
		if (inside || box.maxY <= 0) cap(box.maxY)
		if (inside || box.minY >= 0) cap(box.minY)
		wall(center.x, box.maxZ, 0f, x, box.maxZ <= 0)
		wall(center.x, box.minZ, 180f, x, box.minZ >= 0)
		wall(box.maxX, center.z, 90f, z, box.maxX <= 0)
		wall(box.minX, center.z, -90f, z, box.minX >= 0)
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
