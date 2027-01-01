package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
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
import com.modularmc.gtpm.common.data.GTItems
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
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import it.unimi.dsi.fastutil.ints.IntAVLTreeSet
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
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
	private var level: MultiblockPreviewLevel? = null
	private var sourceLevel: Level? = null
	private var mesh: PreviewMesh? = null
	private var loadedPositions: LongList = LongList.of()
	private var lastPosition = 0L
	private var lastLayer = -1
	private var remainingTicks = -1
	private var previewDuration = 0
	private var terminalFingerprint: String? = null
	private var fixedBounds: AABB? = null
	private var lastReport: ProjectionReport? = null
	private var lastReportTick = 0L

	private data class ProjectionReport(val anchor: BlockPos, val rotation: Rotation, val phase: ConstructionPhase)

	@field:VariantEnUS("placement_moving", "Adjusting")
	@field:VariantZhCN("placement_moving", "调整中")
	@field:VariantEnUS("placement_locked", "Locked")
	@field:VariantZhCN("placement_locked", "已固定")
	private var placement: PlacementState? = null

	private class PlacementState(val preview: ResolvedStructure, var anchor: BlockPos, private val baseFront: Direction, private val baseUp: Direction) {
		val fingerprint = preview.fingerprint.toULong(16).toLong()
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

	private object Projection : ISceneBlockRenderHook {
		override fun applyVertexConsumerWrapper(world: Level, pos: BlockPos, state: BlockState, wrapper: WorldSceneRenderer.VertexConsumerWrapper, layer: RenderType, partialTicks: Float) {
			wrapper.setColorMultiplier(0.42f, 0.93f, 1f, 1f)
		}
	}

	private object PlacementProjection : ISceneBlockRenderHook {
		override fun applyVertexConsumerWrapper(world: Level, pos: BlockPos, state: BlockState, wrapper: WorldSceneRenderer.VertexConsumerWrapper, layer: RenderType, partialTicks: Float) {
			wrapper.setColorMultiplier(0.35f, 1f, 0.78f, 0.9f)
		}
	}

	@JvmStatic
	fun cleanPreview() {
		if (!RenderSystem.isOnRenderThread()) {
			RenderSystem.recordRenderCall(::cleanPreview)
			return
		}
		val client = Minecraft.getInstance()
		if (terminalFingerprint != null && sourceLevel === client.level && client.connection?.connection?.isConnected == true) {
			RPCPacketDistributor.rpcToServer("hide_terminal_projection", terminalFingerprint!!.toULong(16).toLong())
		}
		releasePreviewLevel()
		level = null
		sourceLevel = null
		loadedPositions = LongList.of()
		remainingTicks = -1
		lastLayer = -1
		visible.clear()
		terminalFingerprint = null
		fixedBounds = null
		lastReport = null
		placement = null
	}

	@JvmStatic
	fun removePreview(pos: BlockPos) {
		if (placement == null && mesh != null && lastPosition == pos.asLong()) cleanPreview()
	}

	private fun sameController(pos: BlockPos) = sourceLevel === Minecraft.getInstance().level && lastPosition == pos.asLong()

	fun isPreviewVisible(pos: BlockPos, structure: String) = sameController(pos) && structure in visible

	internal fun projectedStructures() = ObjectOpenHashSet(visible)

	internal fun hasTerminalProjection(pos: BlockPos) = fixedBounds != null && sameController(pos)

	fun togglePreview(pos: BlockPos, preview: ResolvedStructure, structure: String, duration: Int) {
		if (!sameController(pos)) cleanPreview()
		if (!visible.add(structure)) visible.remove(structure)
		showTerminalPreview(pos, preview, duration)
	}

	fun updatePreview(pos: BlockPos, preview: ResolvedStructure, duration: Int) {
		if (!sameController(pos) || preview.fingerprint == terminalFingerprint) return
		visible.removeIf { name -> preview.structures.none { it.name == name } }
		showTerminalPreview(pos, preview, duration)
	}

	/** Capture the player's feet once. Only explicit input can move the controller from here. */
	fun beginPlacement(preview: ResolvedStructure, front: Direction, up: Direction) {
		if (preview.cells.isEmpty() || !up.axis.isHorizontal) return
		val origin = Minecraft.getInstance().player?.blockPosition() ?: return
		cleanPreview()
		placement = PlacementState(preview, origin, front, up)
		rebuildPlacement()
	}

	fun placementActive() = placement != null

	internal fun lockPlacement(locked: Boolean) {
		val current = placement ?: return
		current.locked = locked
		current.wheelRemainder = 0.0
	}

	fun cancelPlacement() = cleanPreview()

	fun confirmPlacement() {
		(val anchor, val front, val up, val fingerprint, val collision) = placement ?: return
		if (collision != ConstructionPhase.CLEAR) {
			Minecraft.getInstance().player?.displayClientMessage(Component.translatable("gtpm.multiblock.construction.${collision.name.lowercase()}"), true)
			return
		}
		RPCPacketDistributor.rpcToServer("place_multiblock", anchor, front, up, fingerprint)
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
		rebuildPlacement()
	}

	private fun showTerminalPreview(pos: BlockPos, preview: ResolvedStructure, duration: Int) {
		if (visible.isEmpty()) return cleanPreview()
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val world = MultiblockPreviewLevel(source)
		val positions = LongArrayList(preview.cells.size)
		for (cell in preview.cells) {
			if (cell.controller()) continue
			val at = cell.worldPos ?: continue
			(val targetState, val action, val renderInfo) = cell.contributions.lastOrNull { (val action, val structureName) ->
				action != CellAction.IGNORE_ANY && structureName in visible
			} ?: continue
			if (targetState.isAir || action == CellAction.SKIP || action == CellAction.KEEP) continue
			world.addBlock(at, renderInfo.createBlockInfo())
			world.copyMachineAppearance(source, at, at)
			positions.add(at.asLong())
		}
		beginPreview(source, world, pos, positions, -1, duration, Projection)
		fixedBounds = ConstructionBounds.of(preview, visible).at(pos)
		terminalFingerprint = preview.fingerprint
		lastReport = null
	}

	private fun rebuildPlacement() {
		val current = placement ?: return
		(val preview, val anchor, val rotation) = current
		current.invalidate()
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val world = MultiblockPreviewLevel(source)
		// Keep the complete model inside the preview level even when the player's feet are near a build limit.
		val shape = current.shape
		current.meshY = world.minBuildHeight + (world.height - 1 - shape.low.y - shape.high.y) / 2
		current.bounds = shape.at(BlockPos(0, current.meshY, 0), rotation)
		val positions = LongArrayList(preview.cells.size)
		for (cell in preview.cells) {
			(val targetState, val action, val renderInfo) = cell.representative()
			if (action == CellAction.IGNORE_ANY || targetState.isAir) continue
			val relative = cell.relativePos.rotate(rotation)
			val at = relative.above(current.meshY)
			val target = anchor.offset(relative)
			world.addBlock(at, renderInfo.createBlockInfo(source, target, rotation))
			world.copyMachineAppearance(source, target, at)
			positions.add(at.asLong())
		}
		beginPreview(source, world, anchor, positions, -1, -1, PlacementProjection)
		terminalFingerprint = preview.fingerprint
	}

	/** Repeated controller use cycles through logical layers, followed by the whole structure. */
	@JvmStatic
	fun showPreview(pos: BlockPos, controller: MultiblockControllerMachine, duration: Int) {
		val definition = controller.definition
		if (!definition.isRenderWorldPreview) return
		val source = controller.level ?: return cleanPreview()
		val same = sourceLevel === source && lastPosition == pos.asLong()
		val previousLayer = lastLayer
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
			val layer = if (same && previousLayer + 1 < layers.size) previousLayer + 1 else -1
			val world = MultiblockPreviewLevel(source)
			val positions = previewBlocks(plan, layers.getOrNull(layer), world, source)
			if (generation() != resolution.generation) {
				release(world, positions)
				return@repeat
			}
			if (terminalFingerprint != null) cleanPreview()
			beginPreview(source, world, pos, positions, layer, duration, null)
			if (generation() != resolution.generation) {
				cleanPreview()
				return@repeat
			}
			visible.clear()
			for (structure in plan.executionOrder()) visible.add(structure.structureName)
			terminalFingerprint = null
			return
		}
		cleanPreview()
		GTPM.LOGGER.warn("Pattern generation did not stabilize while publishing the in-world preview for {}", definition.id)
	}

	private fun beginPreview(source: Level, world: MultiblockPreviewLevel, pos: BlockPos, positions: LongList, layer: Int, duration: Int, tint: ISceneBlockRenderHook?) {
		releasePreviewLevel()
		level = world
		sourceLevel = source
		loadedPositions = positions
		lastPosition = pos.asLong()
		lastLayer = layer
		remainingTicks = -1
		previewDuration = duration
		world.setRenderBlocks(positions)
		mesh = PreviewMesh(world, positions, tint, 0.8f)
	}

	private fun previewBlocks(plan: BatchPlan, y: Int?, world: MultiblockPreviewLevel, source: Level): LongList {
		val positions = LongArrayList(plan.mergedCells.size)
		for (merged in plan.mergedCells.values) {
			if (y != null && merged.relativePos.y != y) continue
			val cell = renderRepresentative(merged)
			val pos = cell.worldPos ?: continue
			if (cell.action == CellAction.CONTROLLER || (cell.blockState.isAir && !merged.conflict())) continue
			val info = if (cell.blockState.isAir) PlannedBlockInfo.from(Blocks.WHITE_STAINED_GLASS.defaultBlockState()) else cell.blockInfo
			world.addBlock(pos, info.createBlockInfo())
			world.copyMachineAppearance(source, pos, pos)
			positions.add(pos.asLong())
		}
		return positions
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
		val source = sourceLevel ?: return
		val client = Minecraft.getInstance()
		if (source !== client.level || (remainingTicks > 0 && --remainingTicks == 0)) return cleanPreview()
		val fingerprint = terminalFingerprint ?: return
		val player = client.player ?: return cleanPreview()
		if (!player.isAlive || player.isSpectator || client.connection?.connection?.isConnected != true) return cleanPreview()
		val current = placement
		if (current?.locked == false && !player.isHolding(GTItems.TERMINAL.get())) return cleanPreview()
		val report = if (current == null) {
			ProjectionReport(BlockPos.of(lastPosition), Rotation.NONE, ConstructionPhase.LOCATING)
		} else {
			current.tick(source, checkNotNull(level))
			ProjectionReport(current.anchor, current.rotation, current.collision)
		}
		if (lastReport == report && source.gameTime - lastReportTick < 10) return
		lastReport = report
		lastReportTick = source.gameTime
		RPCPacketDistributor.rpcToServer("move_terminal_projection", fingerprint.toULong(16).toLong(), report.anchor, report.rotation, report.phase)
	}

	@JvmStatic
	fun renderInWorldPreview(poseStack: PoseStack, camera: Camera, partialTicks: Float) {
		val eye = camera.position
		ConstructionOverlays.render(poseStack, eye, partialTicks)
		val active = mesh ?: return
		val current = placement
		val offset = current?.displayOffset(partialTicks) ?: Vec3.ZERO
		val translation = offset.subtract(eye)
		try {
			poseStack.pushPose()
			try {
				cameraView.set(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose())
				poseStack.translate(translation.x, translation.y, translation.z)
				modelView.set(cameraView).translate(translation.x.toFloat(), translation.y.toFloat(), translation.z.toFloat())
				if (active.compile(modelView)) {
					if (remainingTicks == -1) remainingTicks = previewDuration
					active.render(modelView, RenderSystem.getProjectionMatrix(), poseStack, partialTicks, cameraView, translation)
				}
			} finally {
				poseStack.popPose()
			}
			// The frame remains responsive while the mesh compiles over multiple frames.
			if (current != null) {
				ConstructionFrame.draw(poseStack, eye, current.bounds.move(offset), current.collision)
			} else {
				fixedBounds?.let { ConstructionFrame.draw(poseStack, eye, it, ConstructionPhase.LOCATING) }
			}
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.warn("Could not render the in-world multiblock preview at {}", BlockPos.of(lastPosition), exception)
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
		val pose = graphics.pose()
		pose.pushPose()
		try {
			pose.translate(7f, 7f, 0f)
			val scale = minOf(1f, (graphics.guiWidth() / 2f - 14f) / width)
			pose.scale(scale, scale, 1f)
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
		} finally {
			pose.popPose()
		}
	}

	private fun releasePreviewLevel() {
		mesh?.close()
		mesh = null
		level?.let { release(it, loadedPositions) }
	}

	private fun release(world: MultiblockPreviewLevel, positions: LongList) {
		world.setBlockFilter(null)
		val pos = BlockPos.MutableBlockPos()
		for (i in positions.indices) world.getBlockEntity(pos.set(positions.getLong(i)))?.setRemoved()
	}
}
