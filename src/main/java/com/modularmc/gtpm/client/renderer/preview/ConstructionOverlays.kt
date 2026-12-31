package com.modularmc.gtpm.client.renderer.preview

import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase.*

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.mojang.blaze3d.vertex.PoseStack
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.util.UUID
import kotlin.math.min

/** Render-thread state, independent of the player's own preview mesh and terminal screen. */
@OnlyIn(Dist.CLIENT)
internal object ConstructionOverlays {
	private const val HOLD = 10
	private const val FADE = 10
	private const val TIMEOUT = 40
	private val sites = Object2ObjectOpenHashMap<UUID, Site>()
	private var world: ClientLevel? = null

	private fun world(): ClientLevel? {
		val level = Minecraft.getInstance().level
		if (world !== level) {
			sites.clear()
			world = level
		}
		return level
	}

	fun update(dimension: ResourceLocation, id: UUID, bounds: AABB, phase: ConstructionPhase, progress: Float) {
		val level = world() ?: return
		if (level.dimension().location() != dimension) return
		val time = level.gameTime + Minecraft.getInstance().timer.getGameTimeDeltaPartialTick(false).toDouble()
		val site = sites[id]
		if (site == null) {
			sites[id] = Site(bounds, phase, progress, time)
		} else {
			site.update(bounds, phase, progress, time)
		}
	}

	fun remove(dimension: ResourceLocation, id: UUID) {
		if (world()?.dimension()?.location() == dimension) sites.remove(id)
	}

	fun tick() {
		val level = world() ?: return
		if (!sites.isEmpty()) sites.values.removeIf { it.expired(level.gameTime) }
	}

	fun render(pose: PoseStack, eye: Vec3, partialTick: Float) {
		val level = world() ?: return
		if (sites.isEmpty()) return
		val time = level.gameTime + partialTick.toDouble()
		for (site in sites.values) site.draw(pose, eye, time)
	}

	private class Site(var bounds: AABB, var phase: ConstructionPhase, var target: Float, var updated: Double) {
		private var start = target
		private var duration = 0.0
		private var movement = Vec3.ZERO

		// Ease from the last displayed value, never predicting unconfirmed placements.
		private fun progress(time: Double): Float {
			if (duration == 0.0) return target
			val remaining = (1 - (time - updated) / duration).coerceIn(0.0, 1.0).toFloat()
			return target - (target - start) * remaining * remaining
		}

		private fun position(time: Double) = if (movement != Vec3.ZERO && time - updated < 1) bounds.move(movement.scale(1 - (time - updated).coerceAtLeast(0.0))) else bounds

		fun update(box: AABB, next: ConstructionPhase, value: Float, time: Double) {
			start = progress(time)
			duration = if (value == start) 0.0 else min(if (next == COMPLETE) 2.0 else 5.0, (time - updated).coerceAtLeast(1.0))
			movement = if (bounds != box && bounds.xsize == box.xsize && bounds.zsize == box.zsize) position(time).center.subtract(box.center) else Vec3.ZERO
			bounds = box
			phase = next
			target = value
			updated = time
		}

		fun expired(tick: Long) = tick - updated >= if (phase == COMPLETE) duration + HOLD + FADE else TIMEOUT.toDouble()

		fun draw(pose: PoseStack, eye: Vec3, time: Double) {
			val age = time - updated
			val completing = phase == COMPLETE
			val stage = if (completing && age < duration) BUILDING else phase
			val opacity = if (completing) (1 - (age - duration - HOLD) / FADE).coerceIn(0.0, 1.0).toFloat() else 1f
			ConstructionFrame.draw(pose, eye, position(time), stage, progress(time), opacity)
		}
	}
}
