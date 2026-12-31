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
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.sync_system.rpc.RPCPacketDistributor
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets
import com.modularmc.gtpm.client.gui.multiblock.terminal.terminal
import com.modularmc.gtpm.client.renderer.preview.ConstructionOverlays
import com.modularmc.gtpm.client.renderer.preview.PreviewMesh
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.LevelRenderer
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

	@field:VariantEnUS("placement_moving", "Adjusting")
	@field:VariantZhCN("placement_moving", "调整中")
	@field:VariantEnUS("placement_locked", "Locked")
	@field:VariantZhCN("placement_locked", "已固定")
	private var placement: PlacementState? = null

	private class PlacementState(val preview: ResolvedStructure, var anchor: BlockPos, private val baseFront: Direction, private val baseUp: Direction) {
		val fingerprint = preview.fingerprint.toULong(16).toLong()
		val controller: ItemStack = preview.cells.firstOrNull { it.controller() }?.state()?.block?.asItem()?.defaultInstance ?: ItemStack.EMPTY
		var bounds = AABB(BlockPos.ZERO)
		var meshY = 0
		var locked = false
		var wheelDirection: Direction? = null
		var wheelRemainder = 0.0
		var rotation = Rotation.NONE
		val offset: BlockPos get() = anchor.below(meshY)
		val front: Direction get() = rotation.rotate(baseFront)
		val up: Direction get() = if (baseFront.axis.isVertical) rotation.rotate(baseUp) else baseUp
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
		releasePreviewLevel()
		level = null
		sourceLevel = null
		loadedPositions = LongList.of()
		remainingTicks = -1
		lastLayer = -1
		visible.clear()
		terminalFingerprint = null
		placement = null
	}

	@JvmStatic
	fun removePreview(pos: BlockPos) {
		if (placement == null && mesh != null && lastPosition == pos.asLong()) cleanPreview()
	}

	private fun sameController(pos: BlockPos) = sourceLevel === Minecraft.getInstance().level && lastPosition == pos.asLong()

	fun isPreviewVisible(pos: BlockPos, structure: String) = sameController(pos) && structure in visible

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
		(val anchor, val front, val up, val fingerprint) = placement ?: return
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

	internal fun scrollPlacement(delta: Double, shift: Boolean, control: Boolean) {
		val current = placement ?: return
		if (current.locked) return
		val forward = Minecraft.getInstance().player?.direction ?: return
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
		if (steps == 0) return
		current.wheelRemainder -= steps
		if (direction == null) {
			rotatePlacement(steps)
		} else {
			current.anchor = current.anchor.relative(direction, steps)
		}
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
		terminalFingerprint = preview.fingerprint
	}

	private fun rebuildPlacement() {
		val current = placement ?: return
		(val preview, val anchor, val rotation) = current
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val world = MultiblockPreviewLevel(source)
		// Keep the complete model inside the preview level even when the player's feet are near a build limit.
		val [low, high] = preview.verticalBounds()
		current.meshY = world.minBuildHeight + (world.height - 1 - low - high) / 2
		val positions = LongArrayList(preview.cells.size)
		var minX = 0
		var minY = current.meshY
		var minZ = 0
		var maxX = 0
		var maxY = current.meshY
		var maxZ = 0
		for (cell in preview.cells) {
			(val targetState, val action, val renderInfo) = cell.representative()
			if (action == CellAction.IGNORE_ANY) continue
			val relative = cell.relativePos.rotate(rotation)
			val at = relative.above(current.meshY)
			minX = minOf(minX, at.x)
			minY = minOf(minY, at.y)
			minZ = minOf(minZ, at.z)
			maxX = maxOf(maxX, at.x)
			maxY = maxOf(maxY, at.y)
			maxZ = maxOf(maxZ, at.z)
			if (targetState.isAir) continue
			val target = anchor.offset(relative)
			world.addBlock(at, renderInfo.createBlockInfo(source, target, rotation))
			world.copyMachineAppearance(source, target, at)
			positions.add(at.asLong())
		}
		current.bounds = AABB(minX.toDouble(), minY.toDouble(), minZ.toDouble(), maxX + 1.0, maxY + 1.0, maxZ + 1.0)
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
		if ((sourceLevel != null && sourceLevel !== Minecraft.getInstance().level) || (remainingTicks > 0 && --remainingTicks == 0)) cleanPreview()
	}

	@JvmStatic
	fun renderInWorldPreview(poseStack: PoseStack, camera: Camera, partialTicks: Float) {
		ConstructionOverlays.render(poseStack, camera.position, partialTicks)
		val active = mesh ?: return
		poseStack.pushPose()
		try {
			val eye = camera.position
			// Keep the baked mesh and its block entities when only the target position changes.
			val offset = placement?.offset ?: BlockPos.ZERO
			poseStack.translate(offset.x - eye.x, offset.y - eye.y, offset.z - eye.z)
			modelView.set(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose())
			if (!active.compile(modelView)) return
			if (remainingTicks == -1) remainingTicks = previewDuration
			active.render(modelView, RenderSystem.getProjectionMatrix(), poseStack, partialTicks)
			renderPlacementOutline(poseStack, offset)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.warn("Could not render the in-world multiblock preview at {}", BlockPos.of(lastPosition), exception)
			cleanPreview()
		} finally {
			poseStack.popPose()
		}
	}

	private fun renderPlacementOutline(poseStack: PoseStack, offset: BlockPos) {
		(val bounds, val locked) = placement ?: return
		val source = sourceLevel ?: return
		val projection = level ?: return
		val pos = BlockPos.MutableBlockPos()
		val blocked = loadedPositions.indices.any { index ->
			val packed = loadedPositions.getLong(index)
			val installed = source.getBlockState(pos.set(packed).move(offset))
			!installed.isAir && installed != projection.getBlockState(pos.set(packed))
		}
		val buffer = Minecraft.getInstance().renderBuffers().bufferSource()
		val lines = buffer.getBuffer(RenderType.lines())
		when {
			blocked -> LevelRenderer.renderLineBox(poseStack, lines, bounds, 1f, 0.25f, 0.2f, 1f)
			locked -> LevelRenderer.renderLineBox(poseStack, lines, bounds, 0.25f, 0.7f, 1f, 1f)
			else -> LevelRenderer.renderLineBox(poseStack, lines, bounds, 0.25f, 1f, 0.55f, 1f)
		}
		buffer.endBatch(RenderType.lines())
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
	private val cancelHint = Component.literal("Esc") to terminal("placement_cancel")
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
		val wheelWidth = wheelActions.maxOf { [modifier, action] -> font.width(modifier) + font.width(action) } + font.width(wheel) + 28
		val width = maxOf(152, maxOf(lockHint.width(), unlockHint.width()) + second + last + 30, font.width(coords) + 50, wheelWidth)
		val right = width - 7
		val footer = if (locked) 42 else 94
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
			if (!locked) {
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
