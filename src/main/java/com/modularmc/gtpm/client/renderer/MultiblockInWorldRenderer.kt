package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.autobuild.plan.MergedPlanCell
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlannedBlockInfo
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlannedCell
import com.modularmc.gtpm.api.multiblock.preview.ConstructionBounds
import com.modularmc.gtpm.api.multiblock.preview.ConstructionPhase
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacketDistributor
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets
import com.modularmc.gtpm.client.gui.multiblock.terminal.terminal
import com.modularmc.gtpm.client.renderer.preview.ConstructionFrame
import com.modularmc.gtpm.client.renderer.preview.ConstructionOverlays
import com.modularmc.gtpm.client.renderer.preview.PreviewMesh
import com.modularmc.gtpm.client.renderer.preview.withPose
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.item.behavior.fingerprintValue
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import it.unimi.dsi.fastutil.ints.IntAVLTreeSet
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import org.joml.Matrix4f

/** Owns one world overlay on the render thread. The terminal supplies an already resolved server snapshot. */
@TransPrefix(valuePrefix = "gtpm.multiblock.autobuild.terminal")
@OnlyIn(Dist.CLIENT)
object MultiblockInWorldRenderer {
	private const val MAX_PATTERN_PUBLICATION_ATTEMPTS = 8
	private val cameraView = Matrix4f()
	private val modelView = Matrix4f()
	private val visible = ObjectOpenHashSet<String>()
	private val placement get() = active?.placement

	@field:VariantEnUS("placement_moving", "Adjusting")
	@field:VariantZhCN("placement_moving", "调整中")
	@field:VariantEnUS("placement_locked", "Locked")
	@field:VariantZhCN("placement_locked", "已固定")
	private var active: WorldPreview? = null
		set(value) {
			field?.close()
			field = value
		}

	private class ProjectionReport(val anchor: BlockPos, val rotation: Rotation, val phase: ConstructionPhase, val tick: Long)

	/** One lifetime for the dummy level, its block entities and the mesh backed by those positions. */
	private class WorldPreview(val source: Level, pos: BlockPos, capacity: Int, val layer: Int = -1, val duration: Int = -1, val placement: PlacementState? = null, terminal: ResolvedStructure? = placement?.preview) {
		val origin = pos.immutable()
		val world = MultiblockPreviewLevel(source)
		val fingerprint = terminal?.fingerprintValue
		val fixedBounds = if (terminal != null && placement == null) ConstructionBounds.of(terminal, visible).at(origin) else null
		private val positions = LongArrayList(capacity)
		private val tint = when {
			placement != null -> Tint.PLACEMENT
			terminal != null -> Tint.PROJECTION
			else -> null
		}
		val mesh = PreviewMesh(world, positions, tint, 0.8f)
		var remainingTicks = -1
		var lastReport: ProjectionReport? = null

		fun add(at: BlockPos, info: MultiblockBlockInfo, target: BlockPos = at) {
			world.addBlock(at, info)
			world.copyMachineAppearance(source, target, at)
			positions.add(at.asLong())
		}

		fun publish() {
			world.setRenderBlocks(positions)
			active = this
		}

		fun close() {
			mesh.close()
			world.setBlockFilter(null)
			val pos = BlockPos.MutableBlockPos()
			for (i in positions.indices) world.getBlockEntity(pos.set(positions.getLong(i)))?.setRemoved()
		}
	}

	private class PlacementState(val preview: ResolvedStructure, var anchor: BlockPos, private val baseFront: Direction, private val baseUp: Direction) {
		val controller: ItemStack = preview.cells.firstOrNull { it.controller() }?.state()?.block?.asItem()?.defaultInstance ?: ItemStack.EMPTY
		val shape = ConstructionBounds.of(preview)
		var bounds = shape.at(BlockPos.ZERO)
		var meshY = 0
		var locked = false
		var wheelDirection: Direction? = null
		var wheelRemainder = 0.0
		var rotation = Rotation.NONE
		val front: Direction get() = rotation.rotate(baseFront)
		val up: Direction get() = if (baseFront.axis.isVertical) rotation.rotate(baseUp) else baseUp
		private var previous = anchor
		private var current = anchor
		private var cursor = 0
		var collision = ConstructionPhase.LOCATING
			private set

		fun invalidate() {
			cursor = 0
			collision = ConstructionPhase.LOCATING
		}

		/** Include required air, which has no mesh. Recheck a former obstruction before restarting the scan. */
		fun tick(source: Level, projection: MultiblockPreviewLevel) {
			previous = current
			current = anchor
			val pos = BlockPos.MutableBlockPos()
			val cells = preview.cells
			fun blocked(cell: ResolvedStructure.Cell): Boolean {
				if (cell.representative().action == CellAction.IGNORE_ANY) return false
				val relative = cell.relativePos.rotate(rotation)
				pos.setWithOffset(anchor, relative)
				if (!source.isInWorldBounds(pos) || !source.isLoaded(pos) || !source.worldBorder.isWithinBounds(pos)) return true
				val installed = source.getBlockState(pos)
				return !installed.isAir && (relative == BlockPos.ZERO || installed != projection.getBlockState(pos.setWithOffset(relative, 0, meshY, 0)))
			}
			if (collision == ConstructionPhase.BLOCKED) {
				if (blocked(cells[cursor])) return
				invalidate()
			}
			val end = minOf(cells.size, cursor + 8192)
			while (cursor < end) {
				if (blocked(cells[cursor])) {
					collision = ConstructionPhase.BLOCKED
					return
				}
				cursor++
			}
			if (cursor == cells.size) {
				collision = ConstructionPhase.CLEAR
				cursor = 0
			}
		}

		fun displayOffset(partialTick: Float): Vec3 {
			val t = partialTick.toDouble()
			return Vec3(previous.x + (current.x - previous.x) * t, previous.y - meshY + (current.y - previous.y) * t, previous.z + (current.z - previous.z) * t)
		}
	}

	private enum class Tint(val red: Float, val green: Float, val blue: Float, val alpha: Float) : ISceneBlockRenderHook {
		PROJECTION(0.42f, 0.93f, 1f, 1f),
		PLACEMENT(0.35f, 1f, 0.78f, 0.9f),
		;

		override fun applyVertexConsumerWrapper(world: Level, pos: BlockPos, state: BlockState, wrapper: WorldSceneRenderer.VertexConsumerWrapper, layer: RenderType, partialTicks: Float) {
			wrapper.setColorMultiplier(red, green, blue, alpha)
		}
	}

	@JvmStatic
	fun cleanPreview() {
		if (!RenderSystem.isOnRenderThread()) {
			RenderSystem.recordRenderCall(::cleanPreview)
			return
		}
		val client = Minecraft.getInstance()
		val preview = active
		if (preview?.fingerprint != null && preview.source === client.level && client.connection?.connection?.isConnected == true) {
			RPCPacketDistributor.rpcToServer("hide_terminal_projection", preview.fingerprint)
		}
		active = null
		visible.clear()
	}

	@JvmStatic
	fun removePreview(pos: BlockPos) {
		if (placement == null && active?.origin == pos) cleanPreview()
	}

	private fun sameController(pos: BlockPos) = active?.origin == pos && active?.source === Minecraft.getInstance().level

	fun isPreviewVisible(pos: BlockPos, structure: String) = sameController(pos) && structure in visible

	internal fun projectedStructures() = ObjectOpenHashSet(visible)

	internal fun hasTerminalProjection(pos: BlockPos) = active?.fixedBounds != null && sameController(pos)

	fun togglePreview(pos: BlockPos, preview: ResolvedStructure, structure: String, duration: Int) {
		if (!sameController(pos)) cleanPreview()
		if (!visible.add(structure)) visible.remove(structure)
		showTerminalPreview(pos, preview, duration)
	}

	fun updatePreview(pos: BlockPos, preview: ResolvedStructure, duration: Int) {
		if (!sameController(pos) || preview.fingerprintValue == active?.fingerprint) return
		visible.removeIf { name -> preview.structures.none { it.name == name } }
		showTerminalPreview(pos, preview, duration)
	}

	/** Capture the player's feet once. Only explicit input can move the controller from here. */
	fun beginPlacement(preview: ResolvedStructure, front: Direction, up: Direction) {
		if (preview.cells.isEmpty() || !up.axis.isHorizontal) return
		val origin = Minecraft.getInstance().player?.blockPosition() ?: return
		cleanPreview()
		rebuildPlacement(PlacementState(preview, origin, front, up))
	}

	fun placementActive() = placement != null

	internal fun lockPlacement(locked: Boolean) {
		val current = placement ?: return
		current.locked = locked
		current.wheelRemainder = 0.0
	}

	fun confirmPlacement() {
		(val anchor, val front, val up, val preview, val collision) = placement ?: return
		if (collision != ConstructionPhase.CLEAR) {
			Minecraft.getInstance().player?.displayClientMessage(Component.translatable("gtpm.multiblock.construction.${collision.name.lowercase()}"), true)
			return
		}
		RPCPacketDistributor.rpcToServer("place_multiblock", anchor, front, up, preview.fingerprintValue)
		cleanPreview()
	}

	@field:VariantEnUS("placement_wheel", "Wheel")
	@field:VariantZhCN("placement_wheel", "滚轮")
	@field:VariantEnUS("placement_forward", "Forward / back")
	@field:VariantZhCN("placement_forward", "前后移动")
	@field:VariantEnUS("placement_side", "Left / right")
	@field:VariantZhCN("placement_side", "左右移动")
	@field:VariantEnUS("placement_vertical", "Up / down")
	@field:VariantZhCN("placement_vertical", "上下移动")
	@field:VariantEnUS("placement_rotate", "Rotate 90°")
	@field:VariantZhCN("placement_rotate", "旋转 90°")
	private val wheelActions = arrayOf(
		"" to terminal("placement_forward"),
		"Shift + " to terminal("placement_side"),
		"Ctrl + " to terminal("placement_vertical"),
		"Ctrl + Shift + " to terminal("placement_rotate"),
	)
	private val wheelLabel = terminal("placement_wheel")

	internal fun scrollPlacement(delta: Double, shift: Boolean, control: Boolean): Boolean {
		val current = placement ?: return false
		if (current.locked) return false
		val forward = Minecraft.getInstance().player?.direction ?: return false
		val direction = when {
			control && shift -> null
			control -> Direction.UP
			shift -> forward.clockWise
			else -> forward
		}
		// A partial wheel notch belongs to one direction only, including on high-resolution mice.
		if (direction != current.wheelDirection || delta * current.wheelRemainder < 0) current.wheelRemainder = 0.0
		current.wheelDirection = direction
		current.wheelRemainder += delta
		val steps = current.wheelRemainder.toInt()
		if (steps == 0) return true
		current.wheelRemainder -= steps
		if (direction == null) {
			rotatePlacement(steps)
		} else {
			current.anchor = current.anchor.relative(direction, steps)
			current.invalidate()
		}
		return true
	}

	internal fun rotatePlacement(steps: Int) {
		val current = placement ?: return
		if (current.locked || steps % 4 == 0) return
		current.rotation = current.rotation.getRotated(Rotation.entries[Math.floorMod(steps, 4)])
		rebuildPlacement(current)
	}

	private fun showTerminalPreview(pos: BlockPos, preview: ResolvedStructure, duration: Int) {
		if (visible.isEmpty()) return cleanPreview()
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val model = WorldPreview(source, pos, preview.cells.size, duration = duration, terminal = preview)
		for (cell in preview.cells) {
			if (cell.controller()) continue
			val at = cell.worldPos ?: continue
			(val targetState, val action, val renderInfo) = cell.contributions.lastOrNull { (val action, val structureName) ->
				action != CellAction.IGNORE_ANY && structureName in visible
			} ?: continue
			if (targetState.isAir || action == CellAction.SKIP || action == CellAction.KEEP) continue
			model.add(at, renderInfo.createBlockInfo())
		}
		model.publish()
	}

	private fun rebuildPlacement(current: PlacementState) {
		(val preview, val anchor, val rotation) = current
		current.invalidate()
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val model = WorldPreview(source, anchor, preview.cells.size, placement = current)
		// Keep the complete model inside the preview level even when the player's feet are near a build limit.
		val shape = current.shape
		current.meshY = model.world.minBuildHeight + (model.world.height - 1 - shape.low.y - shape.high.y) / 2
		current.bounds = shape.at(BlockPos(0, current.meshY, 0), rotation)
		for (cell in preview.cells) {
			(val targetState, val action, val renderInfo) = cell.representative()
			if (action == CellAction.IGNORE_ANY || targetState.isAir) continue
			val relative = cell.relativePos.rotate(rotation)
			val target = anchor.offset(relative)
			model.add(relative.above(current.meshY), renderInfo.createBlockInfo(source, target, rotation), target)
		}
		model.publish()
	}

	/** Repeated controller use cycles through logical layers, followed by the whole structure. */
	@JvmStatic
	fun showPreview(pos: BlockPos, controller: MultiblockControllerMachine, duration: Int) {
		val definition = controller.definition
		if (!definition.isRenderWorldPreview) return
		val source = controller.level ?: return cleanPreview()
		val previousLayer = active?.takeIf { it.source === source && it.origin == pos }?.layer
		val planner = BatchPlanner()
		repeat(MAX_PATTERN_PUBLICATION_ATTEMPTS) {
			val resolution = try {
				PatternGenerationGuard.resolve(::generation) {
					planner.resolveControllerPreview(controller, defaultPreviewRequest(controller, planner))
				}
			} catch (exception: RuntimeException) {
				cleanPreview()
				GTPM.LOGGER.warn("Could not resolve the in-world multiblock preview for {}", definition.id, exception)
				return
			}
			val plan = resolution.value
			if (plan.sharedProblems.isNotEmpty() || plan.mergedCells.isEmpty()) return cleanPreview()
			val heights = IntAVLTreeSet()
			for (relative in plan.mergedCells.keys) heights.add(relative.y)
			val layers = heights.toIntArray()
			val layer = if (previousLayer != null && previousLayer + 1 < layers.size) previousLayer + 1 else -1
			val model = WorldPreview(source, pos, plan.mergedCells.size, layer, duration)
			model.previewBlocks(plan, layers.getOrNull(layer))
			if (generation() != resolution.generation) {
				model.close()
				return@repeat
			}
			if (active?.fingerprint != null) cleanPreview()
			model.publish()
			if (generation() != resolution.generation) {
				cleanPreview()
				return@repeat
			}
			visible.clear()
			for (structure in plan.executionOrder()) visible.add(structure.structureName)
			return
		}
		cleanPreview()
		GTPM.LOGGER.warn("Pattern generation did not stabilize while publishing the in-world preview for {}", definition.id)
	}

	private fun WorldPreview.previewBlocks(plan: BatchPlan, y: Int?) {
		for (merged in plan.mergedCells.values) {
			if (y != null && merged.relativePos.y != y) continue
			val cell = renderRepresentative(merged)
			val pos = cell.worldPos ?: continue
			if (cell.action == CellAction.CONTROLLER || (cell.blockState.isAir && !merged.conflict())) continue
			val info = if (cell.blockState.isAir) PlannedBlockInfo.from(Blocks.WHITE_STAINED_GLASS.defaultBlockState()) else cell.blockInfo
			add(pos, info.createBlockInfo())
		}
	}

	private fun renderRepresentative(merged: MergedPlanCell): PlannedCell {
		val cell = merged.representative()
		if (!merged.conflict() || !cell.blockState.isAir) return cell
		return merged.contributors.lastOrNull { it.action != CellAction.IGNORE_ANY && !it.blockState.isAir } ?: cell
	}

	private fun defaultPreviewRequest(controller: MultiblockControllerMachine, planner: BatchPlanner): BatchRequest {
		val definition = controller.definition
		val order = definition.structureOrder
		val main = MultiblockControllerMachine.DEFAULT_STRUCTURE.takeIf { it in order } ?: order.first()
		val required = definition.getRequiredStructures(main)
		val requests = order.stream().filter { it == main || it in required }
			.map { planner.defaultStructureOptions(definition, it) }.collect(ObjectImmutableList.toList())
		return BatchRequest(requests, BuildScope.FILL, true, ObjectList.of())
	}

	@JvmStatic
	fun onClientTick() {
		ConstructionOverlays.tick()
		val model = active ?: return
		val client = Minecraft.getInstance()
		if (model.source !== client.level || (model.remainingTicks > 0 && --model.remainingTicks == 0)) return cleanPreview()
		val fingerprint = model.fingerprint ?: return
		val player = client.player ?: return cleanPreview()
		if (!player.isAlive || player.isSpectator || client.connection?.connection?.isConnected != true) return cleanPreview()
		val current = model.placement
		if (current?.locked == false && !player.isHolding(GTItems.TERMINAL.get())) return cleanPreview()
		current?.tick(model.source, model.world)
		val anchor = current?.anchor ?: model.origin
		val rotation = current?.rotation ?: Rotation.NONE
		val phase = current?.collision ?: ConstructionPhase.LOCATING
		val tick = model.source.gameTime
		val last = model.lastReport
		if (last != null && tick - last.tick < 10 && last.anchor == anchor && last.rotation == rotation && last.phase == phase) return
		model.lastReport = ProjectionReport(anchor, rotation, phase, tick)
		RPCPacketDistributor.rpcToServer("move_terminal_projection", fingerprint, anchor, rotation, phase)
	}

	@JvmStatic
	fun renderInWorldPreview(poseStack: PoseStack, camera: Camera, partialTicks: Float) {
		val eye = camera.position
		ConstructionOverlays.render(poseStack, eye, partialTicks)
		val model = active ?: return
		val current = model.placement
		val offset = current?.displayOffset(partialTicks) ?: Vec3.ZERO
		val translation = offset.subtract(eye)
		try {
			poseStack.withPose {
				cameraView.set(RenderSystem.getModelViewMatrix()).mul(last().pose())
				translate(translation.x, translation.y, translation.z)
				modelView.set(cameraView).translate(translation.x.toFloat(), translation.y.toFloat(), translation.z.toFloat())
				if (model.mesh.compile(modelView)) {
					if (model.remainingTicks == -1) model.remainingTicks = model.duration
					model.mesh.render(modelView, RenderSystem.getProjectionMatrix(), this, partialTicks, cameraView, translation)
				}
			}
			// The frame remains responsive while the mesh compiles over multiple frames.
			if (current != null) {
				ConstructionFrame.draw(poseStack, eye, current.bounds.move(offset), current.collision)
			} else {
				model.fixedBounds?.let { ConstructionFrame.draw(poseStack, eye, it, ConstructionPhase.LOCATING) }
			}
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.warn("Could not render the in-world multiblock preview at {}", model.origin, exception)
			cleanPreview()
		}
	}

	@field:VariantEnUS("placement_left", "LMB")
	@field:VariantZhCN("placement_left", "左键")
	@field:VariantEnUS("placement_lock", "Lock")
	@field:VariantZhCN("placement_lock", "固定")
	private val lockHint = terminal("placement_left") to terminal("placement_lock")

	@field:VariantEnUS("placement_right", "RMB")
	@field:VariantZhCN("placement_right", "右键")
	@field:VariantEnUS("placement_unlock", "Unlock")
	@field:VariantZhCN("placement_unlock", "解锁")
	private val unlockHint = terminal("placement_right") to terminal("placement_unlock")

	@field:VariantEnUS("placement_middle", "MMB")
	@field:VariantZhCN("placement_middle", "中键")
	@field:VariantEnUS("placement_place", "Place")
	@field:VariantZhCN("placement_place", "放置")
	private val placeHint = terminal("placement_middle") to terminal("placement_place")

	@field:VariantEnUS("placement_cancel", "Cancel")
	@field:VariantZhCN("placement_cancel", "取消")
	@field:VariantEnUS("placement_cancel_keys", "Shift + LMB / Esc")
	@field:VariantZhCN("placement_cancel_keys", "Shift + 左键 / Esc")
	private val cancelHint = terminal("placement_cancel_keys") to terminal("placement_cancel")

	@field:VariantEnUS("placement_switch", "Scroll to switch items · Mining disabled")
	@field:VariantZhCN("placement_switch", "滚轮切换物品 · 左键不会挖掘")
	private val switchHint = terminal("placement_switch")

	@field:VariantEnUS("placement_resume", "Projection locked · Hold the terminal to resume")
	@field:VariantZhCN("placement_resume", "投影已固定 · 手持终端可继续操作")
	private val resumeHint = terminal("placement_resume")
	private val movingLabel = terminal("placement_moving")
	private val lockedLabel = terminal("placement_locked")

	@JvmStatic
	fun renderPlacementHud(graphics: GuiGraphics) {
		val client = Minecraft.getInstance()
		if (client.screen != null) return
		val current = placement ?: return
		(val locked, val controller, val anchor, val rotation) = current
		val font = client.font
		val palette = MachineUIStyles.palette()
		val ink = palette.textColor
		val accent = palette.fluidLabel()
		if (locked && client.player?.isHolding(GTItems.TERMINAL.get()) != true) {
			GuiTextures.BACKGROUND.draw(graphics, 0, 0, 7f, 7f, font.width(resumeHint) + 30, 21)
			GuiTextures.BUTTON_LOCK.draw(graphics, 0, 0, 12f, 11f, 13, 13)
			graphics.drawString(font, resumeHint, 29, 13, ink, false)
			return
		}
		val status = if (locked) lockedLabel else movingLabel
		val icon = if (locked) GuiTextures.BUTTON_LOCK else GuiTextures.BUTTON_UNLOCK
		val coords = "X ${anchor.x}   Y ${anchor.y}   Z ${anchor.z}"
		val angle = "${rotation.ordinal * 90}°"
		val wheel = wheelLabel.string
		val toggle = if (locked) unlockHint else lockHint
		fun Pair<Component, Component>.width() = font.width(first) + font.width(second) + 11
		val first = toggle.width()
		val second = placeHint.width()
		val last = cancelHint.width()
		val hintWidth = if (locked) font.width(switchHint) + 18 else wheelActions.maxOf { [modifier, action] -> font.width(modifier) + font.width(action) } + font.width(wheel) + 28
		val width = maxOf(152, first + second + last + 30, font.width(coords) + 50, hintWidth)
		val right = width - 7
		val footer = if (locked) 56 else 94
		graphics.pose().withPose {
			translate(7f, 7f, 0f)
			val scale = minOf(1f, (graphics.guiWidth() / 2f - 14f) / width)
			scale(scale, scale, 1f)
			GuiTextures.BACKGROUND.draw(graphics, 0, 0, 0f, 0f, width, footer + 21)
			GuiTextures.BACKGROUND_INVERSE.draw(graphics, 0, 0, 6f, 23f, width - 12, 15)
			val statusX = right - font.width(status)
			icon.draw(graphics, 0, 0, statusX - 16f, 6f, 13, 13)
			graphics.renderItem(controller, 5, 4)
			graphics.drawString(font, font.substrByWidth(controller.hoverName, statusX - 43).string, 24, 9, ink, false)
			graphics.drawString(font, status, statusX, 9, if (locked) accent else MultiblockWidgets.success(), false)
			graphics.drawString(font, coords, 10, 27, ink, false)
			graphics.drawString(font, angle, right - 3 - font.width(angle), 27, accent, false)
			if (locked) {
				graphics.drawString(font, switchHint, 9, 43, ink, false)
			} else {
				var y = 43
				for ([modifier, action] in wheelActions) {
					graphics.drawString(font, modifier + wheel, 9, y, accent, false)
					graphics.drawString(font, action, right - 2 - font.width(action), y, ink, false)
					y += 12
				}
			}
			fun action(x: Int, hint: Pair<Component, Component>) {
				val [key, label] = hint
				val keyWidth = font.width(key) + 8
				GuiTextures.BUTTON.draw(graphics, 0, 0, x.toFloat(), footer.toFloat(), keyWidth, 15)
				graphics.drawString(font, key, x + 4, footer + 3, ink, false)
				graphics.drawString(font, label, x + keyWidth + 3, footer + 4, ink, false)
			}
			action(7, toggle)
			action((width + first - second - last) / 2, placeHint)
			action(right - last, cancelHint)
		}
	}
}
