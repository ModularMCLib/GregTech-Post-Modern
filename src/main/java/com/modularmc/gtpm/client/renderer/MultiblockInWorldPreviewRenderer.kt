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
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.modularmc.gtpm.client.renderer.preview.PreviewMesh
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer

import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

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
object MultiblockInWorldPreviewRenderer {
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

	private object Projection : ISceneBlockRenderHook {
		override fun applyVertexConsumerWrapper(
			world: Level, pos: BlockPos, state: BlockState, wrapper: WorldSceneRenderer.VertexConsumerWrapper,
			layer: RenderType, partialTicks: Float
		) {
			wrapper.setColorMultiplier(0.42f, 0.93f, 1f, 1f)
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
	}

	@JvmStatic
	fun removePreview(pos: BlockPos) {
		if (mesh != null && lastPosition == pos.asLong()) cleanPreview()
	}

	private fun sameController(pos: BlockPos) = sourceLevel === Minecraft.getInstance().level && lastPosition == pos.asLong()

	fun isPreviewVisible(pos: BlockPos, structure: String) = sameController(pos) && structure in visible

	fun togglePreview(pos: BlockPos, preview: StructurePreview, structure: String, duration: Int) {
		if (!sameController(pos)) cleanPreview()
		if (!visible.add(structure)) visible.remove(structure)
		showTerminalPreview(pos, preview, duration)
	}

	fun updatePreview(pos: BlockPos, preview: StructurePreview, duration: Int) {
		if (!sameController(pos) || preview.fingerprint == terminalFingerprint) return
		visible.removeIf { name -> preview.structures.none { it.name == name } }
		showTerminalPreview(pos, preview, duration)
	}

	private fun showTerminalPreview(pos: BlockPos, preview: StructurePreview, duration: Int) {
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

	private fun beginPreview(
		source: Level, world: MultiblockPreviewLevel, pos: BlockPos, positions: LongList, layer: Int,
		duration: Int, tint: ISceneBlockRenderHook?
	) {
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
			if (cell.action == CellAction.CONTROLLER || cell.blockState.isAir && !merged.conflict()) continue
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
		if (sourceLevel != null && sourceLevel !== Minecraft.getInstance().level || remainingTicks > 0 && --remainingTicks == 0) cleanPreview()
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
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.warn("Could not render the in-world multiblock preview at {}", BlockPos.of(lastPosition), exception)
			cleanPreview()
		} finally {
			poseStack.popPose()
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
