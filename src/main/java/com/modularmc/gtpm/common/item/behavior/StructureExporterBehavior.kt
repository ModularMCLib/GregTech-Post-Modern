package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHelper
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder
import com.modularmc.gtpm.api.item.component.IItemUIFactory
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.managed.SyncItem
import com.modularmc.gtpm.client.gui.multiblock.export.StructureExportPage

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement

import kotlin.math.abs

/** The held stack remembers the selected source. Resource files are written only by the local player's UI.  */
class StructureExporterBehavior private constructor(stack: ItemStack, registries: RegistryAccess) :
	ItemSyncHolder(stack, registries),
	IItemUIFactory,
	SyncItem {
	@SaveField private var machineId: ResourceLocation? = null

	@SaveField private var dimension: ResourceLocation? = null

	@SaveField private var controller: BlockPos? = null

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.export",
		value = [
			Variant(
				id = "bind",
				source = "Right-click a controller to inspect its definition.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "右键多方块主机查看结构定义。")],
			), Variant(
				id = "corners",
				source = "Sneak-right-click two opposite corners to select a region.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "潜行右键两个对角方块选定区域。")],
			), Variant(
				id = "clear",
				source = "Sneak-right-click in the air to clear the selection.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "潜行对空右键清除选区。")],
			), Variant(
				id = "first",
				source = "A  %s  ·  Sneak-right-click the opposite corner.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已选 A 点 %s，潜行右键另一角。")],
			), Variant(
				id = "second",
				source = "B  %s  ·  %s × %s × %s  ·  Right-click in the air to inspect.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "已选 B 点 %s，范围 %s × %s × %s，对空右键查看。",
					),
				],
			), Variant(
				id = "cleared",
				source = "Selection cleared.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已清除选区。")],
			), Variant(
				id = "open",
				source = "Right-click in the air to open the exporter.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "对空右键打开导出器。")],
			),
		],
	)
	@SaveField
	private var first: BlockPos? = null

	@SaveField private var second: BlockPos? = null

	@SaveField private var scanSelected = false

	@JvmRecord
	data class Selection(val dimension: ResourceLocation?, val controller: BlockPos?, val first: BlockPos?, val second: BlockPos?, val scanSelected: Boolean)

	fun selection() = Selection(dimension, controller, first, second, scanSelected)

	constructor() : this(ItemStack.EMPTY, RegistryAccess.EMPTY)

	override fun createSyncHolder(stack: ItemStack, registries: RegistryAccess) = StructureExporterBehavior(stack, registries)

	override fun onItemUseFirst(stack: ItemStack, context: UseOnContext): InteractionResult {
		val player = context.player ?: return InteractionResult.PASS
		if (player.isSpectator) return InteractionResult.PASS
		val level = context.level
		val pos = context.clickedPos
		if (player.isShiftKeyDown) {
			if (player is ServerPlayer) {
				val state = create(stack, player.registryAccess()) as StructureExporterBehavior
				state.selectCorner(player, pos.immutable())
			}
		} else {
			val host = MetaMachine.getMachine(level, pos) as? MultiblockControllerMachine ?: return InteractionResult.PASS
			if (player is ServerPlayer) {
				val state = create(stack, player.registryAccess()) as StructureExporterBehavior
				state.enterDimension(level)
				state.machineId = host.definition.id
				state.controller = pos.immutable()
				state.scanSelected = false
				state.saveToStack()
				if (!HeldItemUIHelper.open(player, context.hand)) return InteractionResult.FAIL
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide)
	}

	private fun enterDimension(level: Level) {
		val current = level.dimension().location()
		if (current == dimension) return
		dimension = current
		machineId = null
		controller = null
		first = null
		second = null
	}

	private fun selectCorner(player: ServerPlayer, pos: BlockPos) {
		enterDimension(player.level())
		scanSelected = true
		val start = first
		val message = if (start == null || second != null) {
			first = pos
			second = null
			Component.translatable("gtpm.multiblock.export.first", pos.toShortString())
		} else {
			second = pos
			val delta = pos.subtract(start)
			Component.translatable("gtpm.multiblock.export.second", pos.toShortString(), abs(delta.x) + 1, abs(delta.y) + 1, abs(delta.z) + 1)
		}
		saveToStack()
		player.displayClientMessage(message, true)
	}

	override fun use(stack: ItemStack, level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
		if (!player.isShiftKeyDown) return super<IItemUIFactory>.use(stack, level, player, hand)
		if (player is ServerPlayer && !player.isSpectator) {
			val state = create(stack, player.registryAccess()) as StructureExporterBehavior
			state.first = null
			state.second = null
			state.scanSelected = false
			state.saveToStack()
			player.displayClientMessage(Component.translatable("gtpm.multiblock.export.cleared"), true)
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
	}

	override fun canCreateUI(holder: HeldItemUIHolder, player: Player) = !player.isSpectator && holder.syncHolder === this

	override fun isUIStillValid(holder: HeldItemUIHolder, player: Player) = !player.isSpectator && holder.isHoldingOpenedStack

	override fun createUI(holder: HeldItemUIHolder, player: Player): UI {
		if (player is ServerPlayer) return UI.of(UITemplate.setBounds(UIElement(), 0, 0, 300, 200))
		return StructureExportPage.create(machineId, selection())
	}
}
