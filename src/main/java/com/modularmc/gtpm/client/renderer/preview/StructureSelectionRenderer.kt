package com.modularmc.gtpm.client.renderer.preview

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder.Companion.create
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.RenderType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.RenderLevelStageEvent

/** Render only the current held selection. The provisional second corner follows the player's crosshair. */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = [Dist.CLIENT])
object StructureSelectionRenderer {
	private var lastData: SyncFieldData? = null
	private var selection: StructureExporterBehavior.Selection? = null

	@JvmStatic
	@SubscribeEvent
	fun render(event: RenderLevelStageEvent) {
		if (event.getStage() !== RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return
		val client = Minecraft.getInstance()
		val player = client.player
		if (player == null || client.screen != null || client.options.hideGui) return
		var stack = player.getMainHandItem()
		if (!stack.`is`(GTItems.STRUCTURE_EXPORTER.get())) stack = player.getOffhandItem()
		if (!stack.`is`(GTItems.STRUCTURE_EXPORTER.get())) return
		val data = stack.get<SyncFieldData>(GTDataComponents.ITEM_DATA)
		if (data !== lastData) {
			val state = create(stack, player.registryAccess()) as StructureExporterBehavior
			selection = state.selection()
			lastData = data
		}
		val region = selection
		if (region == null || region.first == null || (
				player.level().dimension()
					.location() != region.dimension
				)
		) {
			return
		}
		var end = region.second
		if (end == null) {
			end =
				(client.hitResult as? BlockHitResult)?.takeIf { it.type == HitResult.Type.BLOCK }?.blockPos ?: region.first
		}
		val bounds = AABB.encapsulatingFullBlocks(region.first, end)
		val camera = event.getCamera().getPosition()
		val pose = event.getPoseStack()
		val buffers = client.renderBuffers().bufferSource()
		val lines = buffers.getBuffer(RenderType.lines())
		pose.pushPose()
		try {
			pose.translate(-camera.x, -camera.y, -camera.z)
			LevelRenderer.renderLineBox(pose, lines, bounds.inflate(0.005), 0.15f, 0.85f, 1f, 1f)
			LevelRenderer.renderLineBox(pose, lines, AABB(region.first).inflate(0.01), 0.3f, 1f, 0.35f, 1f)
			LevelRenderer.renderLineBox(pose, lines, AABB(end).inflate(0.01), 1f, 0.72f, 0.15f, 1f)
			if (region.controller != null && bounds.contains(region.controller.getCenter())) {
				LevelRenderer.renderLineBox(pose, lines, AABB(region.controller).inflate(0.015), 1f, 1f, 1f, 1f)
			}
		} finally {
			pose.popPose()
		}
		buffers.endBatch(RenderType.lines())
	}
}
