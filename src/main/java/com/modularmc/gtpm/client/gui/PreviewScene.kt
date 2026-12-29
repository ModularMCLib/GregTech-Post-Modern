package com.modularmc.gtpm.client.gui

import com.modularmc.gtpm.api.gui.element.GTSceneElement
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewSelection
import com.modularmc.gtpm.client.gui.multiblock.selection.SelectionVolume
import com.modularmc.gtpm.client.gui.multiblock.selection.SelectionVolume.Companion.between
import com.modularmc.gtpm.client.gui.multiblock.selection.VolumeDrag
import com.modularmc.gtpm.client.renderer.preview.PreviewRenderer

import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace
import it.unimi.dsi.fastutil.longs.LongList
import org.joml.Vector2f
import org.lwjgl.glfw.GLFW

import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Preview-only scene: LDLib camera controls with packed positions and cached geometry. */
@OnlyIn(Dist.CLIENT)
class PreviewScene(x: Int, y: Int, width: Int, height: Int, private val selection: PreviewSelection, private val selectionChanged: Runnable, private val contextMenu: Consumer<Vector2f>) : GTSceneElement(x, y, width, height) {
	private var positions: LongList = LongList.of()
	private val start = Vector2f()
	private val end = Vector2f()
	private var mode = PreviewSelection.Mode.REPLACE
	private var pressed = -1
	private var moved = false
	private var selectionLocked = false
	private var bounds = SelectionVolume(BlockPos.ZERO, BlockPos.ZERO)
	private var volumeDrag: VolumeDrag? = null
	private var activeVolume: SelectionVolume? = null

	init {
		setTickWorld(false)
		addEventListener(UIEvents.MOUSE_LEAVE, UIEventListener { event: UIEvent? -> lastHoverPosFace = null })
		addEventListener(
			UIEvents.DRAG_END,
			UIEventListener { event: UIEvent? ->
				dragging = false
				// LDLib sends mouse-up to the element under the pointer, even when the drag began in this scene.
				if (event!!.relatedTarget !== this) {
					if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT && moved) selectBox()
					cancelGesture()
				}
			},
		)
	}

	fun setLevel(world: MultiblockPreviewLevel) {
		releaseRendererResource()
		dummyWorld = world
		level = dummyWorld
		renderer =
			PreviewRenderer(world, Consumer { renderer: WorldSceneRenderer? -> this.renderBlockOverLay(renderer!!) })
		renderer!!.useOrtho(useOrtho)
		renderer!!.setClipBlock(clipBlock)
		renderer!!.setClipFluid(clipFluid)
		lastSelectedPosFace = null
		lastHoverPosFace = lastSelectedPosFace
		lastClickPosFace = lastHoverPosFace
		lastHoverItem = null
	}

	/** The supplied positions remain unchanged while the renderer compiles them across frames. */
	fun setBlocks(positions: LongList, hook: ISceneBlockRenderHook?, resetCamera: Boolean) {
		(level as MultiblockPreviewLevel).setRenderBlocks(positions)
		var minX = Int.MAX_VALUE
		var minY = Int.MAX_VALUE
		var minZ = Int.MAX_VALUE
		var maxX = Int.MIN_VALUE
		var maxY = Int.MIN_VALUE
		var maxZ = Int.MIN_VALUE
		for (i in positions.indices) {
			val pos = positions.getLong(i)
			minX = min(minX, BlockPos.getX(pos))
			minY = min(minY, BlockPos.getY(pos))
			minZ = min(minZ, BlockPos.getZ(pos))
			maxX = max(maxX, BlockPos.getX(pos))
			maxY = max(maxY, BlockPos.getY(pos))
			maxZ = max(maxZ, BlockPos.getZ(pos))
		}
		val bounds = if (positions.isEmpty()) {
			AABB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
		} else {
			AABB(
				minX.toDouble(),
				minY.toDouble(),
				minZ.toDouble(),
				(maxX + 1).toDouble(),
				(maxY + 1).toDouble(),
				(maxZ + 1).toDouble(),
			)
		}
		(renderer as PreviewRenderer).setBlocks(positions, bounds, hook)
		this.positions = positions
		if (!positions.isEmpty()) {
			this.bounds = SelectionVolume(
				BlockPos(minX, minY, minZ),
				BlockPos(maxX, maxY, maxZ),
			)
		}
		cancelGesture()
		lastHoverPosFace = null
		if (resetCamera) {
			center = bounds.getCenter().toVector3f()
			zoom = (
				3.5 * sqrt(
					max(
						1.0,
						max(
							bounds.getXsize(),
							max(bounds.getYsize(), bounds.getZsize()),
						),
					),
				)
				).toFloat()
		}
		// setLevel installs a new renderer even when the camera itself should stay put.
		renderer!!.setCameraOrtho(range * zoom, range * zoom, range * zoom)
		renderer!!.setCameraLookAt(
			center,
			camZoom().toDouble(),
			Math.toRadians(rotationYaw.toDouble()),
			Math.toRadians(rotationPitch.toDouble()),
		)
	}

	override fun renderBlockOverLay(renderer: WorldSceneRenderer) {
		if (afterWorldRender != null) afterWorldRender.accept(this)
	}

	override fun drawBackgroundAdditional(context: GUIContext) {
		super.drawBackgroundAdditional(context)
		// LDLib finishes the trace after drawing the world and its overlays.
		lastHoverPosFace =
			if (isHover() && !dragging && renderer != null) faceOf(renderer!!.getLastTraceResult()) else null
	}

	override fun onMouseDown(event: UIEvent) {
		if (event.target !== this || !intractable || (selectionLocked && event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT)) return
		if (event.button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
			super.onMouseDown(event)
		} else if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT || event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			pressed = event.button
			moved = false
			mode =
				if (Screen.hasControlDown()) {
					PreviewSelection.Mode.TOGGLE
				} else if (Screen.hasShiftDown()) {
					PreviewSelection.Mode.ADD
				} else {
					PreviewSelection.Mode.REPLACE
				}
			lastClickPosFace = pickFace(event)
			track(event)
			start.set(end)
			if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT && !positions.isEmpty() &&
				renderer is PreviewRenderer
			) {
				volumeDrag = VolumeDrag(
					bounds,
					(renderer as PreviewRenderer).inverseViewProjection(),
					start.x / getContentWidth(),
					start.y / getPaddingHeight(),
					lastClickPosFace,
				)
			}
			dragging = true
			startDrag(this, null)
		}
		event.hasHandler = true
	}

	fun setSelectionLocked(locked: Boolean) {
		selectionLocked = locked
		if (locked) cancelGesture()
	}

	fun isSelectionLocked(): Boolean = selectionLocked

	private fun track(event: UIEvent) {
		val mouse = getLocalMouse(event.x, event.y)
		end.set(
			Math.clamp(mouse.x - getContentX(), 0f, getContentWidth()),
			Math.clamp(mouse.y - getContentY(), 0f, getPaddingHeight()),
		)
	}

	override fun onDragSourceUpdate(event: UIEvent) {
		if (pressed < 0) {
			super.onDragSourceUpdate(event)
		} else {
			track(event)
			if (start.distanceSquared(end) >= DRAG_THRESHOLD * DRAG_THRESHOLD) moved = true
			val drag = volumeDrag
			val current = renderer
			if (moved && drag != null && current is PreviewRenderer) {
				drag.move(
					current.inverseViewProjection(),
					end.x / getContentWidth(),
					end.y / getPaddingHeight(),
					pickFace(event),
				)
				activeVolume = between(drag.origin, drag.target)
			} else if (moved && pressed == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
				val delta = getLocalMouseNormal(event.deltaX, event.deltaY)
				setCameraYawAndPitch(
					(rotationYaw + delta.x + 360) % 360,
					Math.clamp(rotationPitch + delta.y, -89.9f, 89.9f),
				)
			}
		}
		event.hasHandler = true
	}

	override fun onMouseWheel(event: UIEvent) {
		val drag = volumeDrag
		if (drag == null) {
			super.onMouseWheel(event)
			return
		}
		if (event.deltaY == 0f) return
		moved = true
		drag.step(if (event.deltaY > 0) 1 else -1)
		activeVolume = between(drag.origin, drag.target)
		event.stopPropagation()
		event.hasHandler = true
	}

	fun activeVolume(): SelectionVolume? = activeVolume

	fun selectionMode(): PreviewSelection.Mode = mode

	private fun selectBox() {
		val volume = activeVolume ?: return
		val drag = volumeDrag ?: return
		selection.box(volume, drag.target.asLong(), positions, mode)
		activeVolume = null
		selectionChanged.run()
	}

	private fun cancelGesture() {
		dragging = false
		pressed = -1
		activeVolume = null
		volumeDrag = null
		lastClickPosFace = null
		moved = false
	}

	override fun onMouseUp(event: UIEvent) {
		try {
			if (event.target !== this || pressed != event.button || !intractable) return
			event.hasHandler = true
			track(event)
			if (moved) {
				if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT) selectBox()
				return
			}
			val face = pickFace(event)
			if (face != lastClickPosFace) return
			if (pressed == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
				if (face != null && !selectionLocked &&
					(selection.positions().isEmpty() || selection.primary() != face.pos().asLong())
				) {
					selection.focus(face.pos().asLong())
					selectionChanged.run()
				}
				contextMenu.accept(Vector2f(end))
			} else {
				selection.select(if (face == null) LongList.of() else LongList.of(face.pos().asLong()), mode)
				selectionChanged.run()
			}
		} finally {
			cancelGesture()
		}
	}

	private fun pickFace(event: UIEvent): BlockPosFace? {
		if ((renderer !is PreviewRenderer) || getContentWidth() <= 0 || getPaddingHeight() <= 0) {
			return null
		}
		val mouse = getLocalMouse(event.x, event.y)
		return faceOf(
			(renderer as PreviewRenderer).pick(
				(mouse.x - getContentX()) / getContentWidth(),
				(mouse.y - getContentY()) / getPaddingHeight(),
			),
		)
	}

	companion object {
		private const val DRAG_THRESHOLD = 3f

		private fun faceOf(hit: BlockHitResult?): BlockPosFace? = if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
			BlockPosFace(
				hit.blockPos,
				hit.getDirection(),
			)
		} else {
			null
		}
	}
}
