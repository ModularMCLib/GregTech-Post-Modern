package com.modularmc.gtpm.client.renderer.preview

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel

import net.minecraft.client.Minecraft
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.ImmediateWorldSceneRenderer
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer
import com.lowdragmc.lowdraglib2.math.PositionedRect
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import it.unimi.dsi.fastutil.longs.LongList
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.joml.Vector3f

import java.util.function.Consumer

/** Mesh and pointer ray cache for a single preview on the render thread. */
@OnlyIn(Dist.CLIENT)
class PreviewRenderer(private val preview: MultiblockPreviewLevel, private val afterRender: Consumer<WorldSceneRenderer>) : ImmediateWorldSceneRenderer(preview) {
	private val pose = PoseStack()
	private val transform = Matrix4f()
	private val previousTransform = Matrix4f().zero()
	private val inverse = Matrix4f()
	private val viewport = IntArray(4)
	private val near = Vector3f()
	private val far = Vector3f()
	private var mesh: PreviewMesh? = null
	private var hit: BlockHitResult? = null
	private var bounds = AABB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
	private var traceDirty = true
	private var pointerX = 0
	private var pointerY = 0

	init {
		// LDLib only computes hover hits when a callback is installed.
		setOnLookingAt { }
	}

	fun setBlocks(positions: LongList, bounds: AABB, hook: ISceneBlockRenderHook?) {
		mesh?.close()
		mesh = PreviewMesh(preview, positions, hook, 1f)
		this.bounds = bounds.inflate(0.01)
		traceDirty = true
	}

	override fun setupCamera(rectangle: PositionedRect) {
		super.setupCamera(rectangle)
		transform.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix())
		if (transform != previousTransform) {
			previousTransform.set(transform)
			transform.invert(inverse)
			traceDirty = true
		}
		val position = rectangle.position
		val size = rectangle.size
		if (viewport[0] != position.x || viewport[1] != position.y || viewport[2] != size.width || viewport[3] != size.height) {
			viewport[0] = position.x
			viewport[1] = position.y
			viewport[2] = size.width
			viewport[3] = size.height
			traceDirty = true
		}
	}

	override fun unProject(mouseX: Int, mouseY: Int, checkDepth: Boolean): Vector3f {
		if (traceDirty || pointerX != mouseX || pointerY != mouseY) {
			pointerX = mouseX
			pointerY = mouseY
			inverse.unprojectInv(mouseX.toFloat(), mouseY.toFloat(), 0f, viewport, near)
			inverse.unprojectInv(mouseX.toFloat(), mouseY.toFloat(), 1f, viewport, far)
			traceDirty = true
		}
		return far
	}

	override fun rayTrace(hitPos: Vector3f): BlockHitResult? {
		if (!traceDirty) return hit
		traceDirty = false
		val from = Vec3(near)
		val to = Vec3(far)
		val entry = if (bounds.contains(from)) from else bounds.clip(from, to).orElse(null)
		hit = if (entry == null) {
			null
		} else {
			val direction = to.subtract(from).normalize().scale(0.001)
			val exit = bounds.clip(to, from).orElse(to)
			preview.clip(ClipContext(entry.subtract(direction), exit.add(direction), clipBlock, clipFluid, cameraEntity))
		}
		return hit
	}

	fun inverseViewProjection(): Matrix4fc = inverse

	/** Normalized coordinates refer to the last rendered viewport, with the origin at top left. */
	fun pick(horizontal: Float, vertical: Float): BlockHitResult? {
		if (viewport[2] <= 0 || viewport[3] <= 0 || horizontal !in 0f..<1f || vertical !in 0f..<1f) return null
		val x = viewport[0] + (horizontal * viewport[2]).toInt()
		val y = viewport[1] + viewport[3] - 1 - (vertical * viewport[3]).toInt()
		return rayTrace(unProject(x, y, false))
	}

	override fun drawWorld() {
		val current = mesh
		if (current != null) {
			try {
				val modelView = RenderSystem.getModelViewMatrix()
				if (current.compile(modelView)) {
					current.render(modelView, RenderSystem.getProjectionMatrix(), pose, Minecraft.getInstance().timer.getGameTimeDeltaPartialTick(false))
				}
			} catch (failure: RuntimeException) {
				GTPM.LOGGER.error("Could not render multiblock preview", failure)
				releaseResource()
			}
		}
		afterRender.accept(this)
	}

	override fun releaseResource() {
		mesh?.close()
		mesh = null
	}
}
