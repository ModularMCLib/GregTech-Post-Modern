package com.modularmc.gtpm.client.renderer

import com.modularmc.gtpm.GTPM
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
import com.modularmc.gtpm.client.renderer.preview.PreviewMesh
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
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

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("placement_status", "Building · Left-click to place · Shift + left-click to cancel", [Translation(MinecraftLocale.ZH_CN, "搭建中 · 左键放置 · Shift + 左键取消")]),
			Variant("placement_help", "R rotate · Shift+R reverse · Scroll height · Shift+scroll depth · Right-click menu", [Translation(MinecraftLocale.ZH_CN, "R 旋转 · Shift+R 反向 · 滚轮高度 · Shift+滚轮深度 · 右键菜单")]),
		],
	)
	private var placement: PlacementState? = null

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("placement_menu", "Placement", [Translation(MinecraftLocale.ZH_CN, "搭建")]),
			Variant("placement_rotate_left", "Rotate counter-clockwise", [Translation(MinecraftLocale.ZH_CN, "逆时针旋转")]),
			Variant("placement_rotate_right", "Rotate clockwise", [Translation(MinecraftLocale.ZH_CN, "顺时针旋转")]),
			Variant("placement_place", "Place structure", [Translation(MinecraftLocale.ZH_CN, "放置结构")]),
			Variant("placement_cancel", "Cancel", [Translation(MinecraftLocale.ZH_CN, "取消")]),
		],
	)
	private var placementMenuOpen = false

	private data class PlacementState(val preview: ResolvedStructure, val fingerprint: Long, var baseAnchor: BlockPos, var offset: BlockPos = BlockPos.ZERO, val baseFront: Direction, val up: Direction, var turns: Int = 0) {
		val anchor get() = baseAnchor.offset(offset)
		val front get() = rotateDirection(baseFront, turns)
		val rotation get() = when (turns and 3) {
			1 -> Rotation.CLOCKWISE_90
			2 -> Rotation.CLOCKWISE_180
			3 -> Rotation.COUNTERCLOCKWISE_90
			else -> Rotation.NONE
		}

		fun relative(pos: BlockPos): BlockPos = when (turns and 3) {
			1 -> BlockPos(-pos.z, pos.y, pos.x)
			2 -> BlockPos(-pos.x, pos.y, -pos.z)
			3 -> BlockPos(pos.z, pos.y, -pos.x)
			else -> pos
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
		releasePreviewLevel()
		level = null
		sourceLevel = null
		loadedPositions = LongList.of()
		remainingTicks = -1
		lastLayer = -1
		visible.clear()
		terminalFingerprint = null
		placement = null
		placementMenuOpen = false
	}

	@JvmStatic
	fun removePreview(pos: BlockPos) {
		if (mesh != null && lastPosition == pos.asLong()) cleanPreview()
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

	/** Start a movable, whole-structure projection. The anchor follows the crosshair until confirmed. */
	fun beginPlacement(preview: ResolvedStructure, anchor: BlockPos, front: Direction, up: Direction) {
		if (preview.cells.isEmpty() || front.axis == up.axis) return
		cleanPreview()
		placement = PlacementState(preview, preview.fingerprint.toULong(16).toLong(), anchor, baseFront = front, up = up)
		rebuildPlacement()
	}

	fun placementActive() = placement != null

	fun placementMenuOpen() = placementMenuOpen

	fun togglePlacementMenu() {
		if (placement != null) placementMenuOpen = !placementMenuOpen
	}

	fun closePlacementMenu() {
		placementMenuOpen = false
	}

	fun cancelPlacement() = cleanPreview()

	fun confirmPlacement() {
		val current = placement ?: return
		RPCPacketDistributor.rpcToServer("place_multiblock", current.anchor, current.front, current.up, current.fingerprint)
		cleanPreview()
	}

	fun scrollPlacement(delta: Int, depth: Boolean) {
		val current = placement ?: return
		val direction = if (depth) current.front else Direction.UP
		current.offset = current.offset.relative(direction, delta)
		rebuildPlacement()
	}

	fun rotatePlacement(clockwise: Boolean) {
		val current = placement ?: return
		current.turns = (current.turns + if (clockwise) 1 else 3) and 3
		rebuildPlacement()
	}

	fun handlePlacementMenuClick(x: Int, y: Int): Boolean {
		if (!placementMenuOpen) return false
		if (x !in MENU_X..MENU_RIGHT) return true
		when (y) {
			in MENU_TOP + 22..MENU_TOP + 39 -> rotatePlacement(false)
			in MENU_TOP + 42..MENU_TOP + 59 -> rotatePlacement(true)
			in MENU_TOP + 62..MENU_TOP + 79 -> confirmPlacement()
			in MENU_TOP + 82..MENU_TOP + 99 -> cancelPlacement()
			else -> return true
		}
		return true
	}

	private fun showTerminalPreview(pos: BlockPos, preview: ResolvedStructure, duration: Int) {
		if (visible.isEmpty()) return cleanPreview()
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val world = MultiblockPreviewLevel(source)
		val positions = LongArrayList(preview.cells.size)
		for (cell in preview.cells) {
			if (cell.controller()) continue
			val at = cell.worldPos ?: continue
			val part = cell.contributions.lastOrNull { it.action != CellAction.IGNORE_ANY && it.structureName in visible } ?: continue
			if (part.targetState.isAir || part.action == CellAction.SKIP || part.action == CellAction.KEEP) continue
			world.addBlock(at, part.renderInfo.createBlockInfo())
			world.copyMachineAppearance(source, at, at)
			positions.add(at.asLong())
		}
		beginPreview(source, world, pos, positions, -1, duration, Projection)
		terminalFingerprint = preview.fingerprint
	}

	private fun rebuildPlacement() {
		val current = placement ?: return
		val source = Minecraft.getInstance().level ?: return cleanPreview()
		val world = MultiblockPreviewLevel(source)
		val positions = LongArrayList(current.preview.cells.size)
		for (cell in current.preview.cells) {
			val part = cell.representative()
			if (part.action == CellAction.IGNORE_ANY || part.targetState.isAir) continue
			val at = current.anchor.offset(current.relative(cell.relativePos))
			world.addBlock(at, part.renderInfo.createBlockInfo(source, at, current.rotation))
			world.copyMachineAppearance(source, at, at)
			positions.add(at.asLong())
		}
		beginPreview(source, world, current.anchor, positions, -1, -1, PlacementProjection)
		terminalFingerprint = current.preview.fingerprint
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
		val current = placement
		if (current != null) {
			val client = Minecraft.getInstance()
			val hit = client.hitResult as? BlockHitResult
			val base = if (hit?.type == HitResult.Type.BLOCK) {
				hit.blockPos.relative(hit.direction)
			} else {
				client.player?.blockPosition()?.relative(Direction.UP)
			}
			if (base != null && base != current.baseAnchor) {
				current.baseAnchor = base
				rebuildPlacement()
			}
			return
		}
		if ((sourceLevel != null && sourceLevel !== Minecraft.getInstance().level) || (remainingTicks > 0 && --remainingTicks == 0)) cleanPreview()
	}

	@JvmStatic
	fun renderInWorldPreview(poseStack: PoseStack, camera: Camera, partialTicks: Float) {
		val active = mesh ?: return
		poseStack.pushPose()
		try {
			val eye = camera.position
			poseStack.translate(-eye.x, -eye.y, -eye.z)
			modelView.set(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose())
			if (!active.compile(modelView)) return
			if (remainingTicks == -1) remainingTicks = previewDuration
			active.render(modelView, RenderSystem.getProjectionMatrix(), poseStack, partialTicks)
			renderPlacementOutline(poseStack, camera)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.warn("Could not render the in-world multiblock preview at {}", BlockPos.of(lastPosition), exception)
			cleanPreview()
		} finally {
			poseStack.popPose()
		}
	}

	private fun renderPlacementOutline(poseStack: PoseStack, camera: Camera) {
		val current = placement ?: return
		val source = sourceLevel ?: return
		val projection = level ?: return
		var minX = Int.MAX_VALUE
		var minY = Int.MAX_VALUE
		var minZ = Int.MAX_VALUE
		var maxX = Int.MIN_VALUE
		var maxY = Int.MIN_VALUE
		var maxZ = Int.MIN_VALUE
		var blocked = false
		for (cell in current.preview.cells) {
			val part = cell.representative()
			if (part.action == CellAction.IGNORE_ANY) continue
			val at = current.anchor.offset(current.relative(cell.relativePos))
			minX = minOf(minX, at.x)
			minY = minOf(minY, at.y)
			minZ = minOf(minZ, at.z)
			maxX = maxOf(maxX, at.x)
			maxY = maxOf(maxY, at.y)
			maxZ = maxOf(maxZ, at.z)
			if (!part.targetState.isAir) {
				val installed = source.getBlockState(at)
				if (!installed.isAir && installed != projection.getBlockState(at)) blocked = true
			}
		}
		if (minX == Int.MAX_VALUE) return
		val color = if (blocked) floatArrayOf(1f, 0.25f, 0.2f) else floatArrayOf(0.25f, 1f, 0.55f)
		val buffer = Minecraft.getInstance().renderBuffers().bufferSource()
		val lines = buffer.getBuffer(RenderType.lines())
		poseStack.pushPose()
		try {
			LevelRenderer.renderLineBox(
				poseStack,
				lines,
				AABB(minX.toDouble(), minY.toDouble(), minZ.toDouble(), (maxX + 1).toDouble(), (maxY + 1).toDouble(), (maxZ + 1).toDouble()),
				color[0],
				color[1],
				color[2],
				1f,
			)
		} finally {
			poseStack.popPose()
		}
		buffer.endBatch(RenderType.lines())
	}

	@JvmStatic
	fun renderPlacementHud(graphics: GuiGraphics) {
		if (placement == null) return
		val font = Minecraft.getInstance().font
		graphics.fill(8, 8, 360, 30, 0xd91b2633.toInt())
		graphics.fill(8, 8, 10, 30, 0xff54f79d.toInt())
		graphics.drawString(font, Component.translatable("gtpm.multiblock.autobuild.terminal.placement_status"), 16, 11, 0xffffffff.toInt(), true)
		graphics.drawString(font, Component.translatable("gtpm.multiblock.autobuild.terminal.placement_help"), 16, 21, 0xffd7e1e8.toInt(), false)
		if (!placementMenuOpen) return
		graphics.fill(MENU_X - 2, MENU_TOP - 2, MENU_RIGHT + 2, MENU_TOP + 102, 0xe61b2633.toInt())
		graphics.fill(MENU_X - 2, MENU_TOP - 2, MENU_RIGHT + 2, MENU_TOP, 0xffd9a441.toInt())
		graphics.drawString(font, Component.translatable("gtpm.multiblock.autobuild.terminal.placement_menu"), MENU_X + 6, MENU_TOP + 5, 0xffffffff.toInt(), true)
		menuButton(graphics, font, MENU_TOP + 22, "rotate_left")
		menuButton(graphics, font, MENU_TOP + 42, "rotate_right")
		menuButton(graphics, font, MENU_TOP + 62, "place")
		menuButton(graphics, font, MENU_TOP + 82, "cancel")
	}

	private fun menuButton(graphics: GuiGraphics, font: Font, y: Int, key: String) {
		graphics.fill(MENU_X + 2, y, MENU_RIGHT - 2, y + 17, 0xff354451.toInt())
		graphics.drawString(font, Component.translatable("gtpm.multiblock.autobuild.terminal.placement_$key"), MENU_X + 8, y + 5, 0xffffffff.toInt(), false)
	}

	private fun rotateDirection(direction: Direction, turns: Int): Direction {
		var result = direction
		repeat(turns and 3) { result = result.getClockWise(Direction.Axis.Y) }
		return result
	}

	private const val MENU_X = 16
	private const val MENU_TOP = 38
	private const val MENU_RIGHT = 196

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
