package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton
import com.modularmc.gtpm.api.machine.fancyconfigurator.AutoStockingConfigurator
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.AutoStockingPart
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.AutoStockingPart.StockingTarget
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart
import com.modularmc.gtpm.utils.ExtendedUseOnContext

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult

import appeng.api.config.Actionable
import appeng.api.networking.IGrid
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.GenericStack
import appeng.api.storage.MEStorage
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import kotlin.math.max

/** 每次刷新按完整 AEKey 筛选一次。直接取用网络的输入显示网络库存。*/
@TransVariants(
	keyPrefix = "gtpm",
	value = [
		Variant(
			id = "gui.me_bus.auto_pull_button",
			source = "Toggle automatic pulling from ME",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "单击以切换ME自动拉取模式")],
		), Variant(
			id = "machine.me.stocking_auto_pull_enabled",
			source = "Auto-Pull Enabled",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME自动拉取已启用")],
		), Variant(
			id = "machine.me.stocking_auto_pull_disabled",
			source = "Auto-Pull Disabled",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME自动拉取已禁用")],
		),
	],
)
abstract class MEStockingInputPartMachine protected constructor(info: BlockEntityCreationInfo, fluid: Boolean, stocking: Boolean, size: Int) :
	MENormalInputPartMachine(info, fluid, stocking, size),
	AutoStockingPart {
	private val top = ObjectHeapPriorityQueue<GenericStack>(size, Comparator.comparingLong(GenericStack::amount))
	private val retained = ObjectOpenHashSet<AEKey>(size)
	private val sorted = arrayOfNulls<GenericStack>(size)

	@SaveField
	@SyncBoth
	private var autoPull = false

	@SaveField
	@SyncBoth
	private var minStackSize = 1

	@SaveField
	@SyncBoth
	private var ticksPerCycle = 40

	protected open fun allowsManualSelection(): Boolean = true

	override fun isAutoPull(): Boolean = !allowsManualSelection() || autoPull

	override fun applyPullMode(automatic: Boolean): Boolean {
		setAutoPull(automatic)
		return automatic == isAutoPull()
	}

	fun setAutoPull(enabled: Boolean) {
		if (!allowsManualSelection() || autoPull == enabled) return
		autoPull = enabled
		if (!isRemote()) autoPullChanged()
	}

	@ServerFieldChangeListener(fieldName = ["autoPull"])
	private fun autoPullChanged() {
		if (!allowsManualSelection()) return
		getSlotList().clearInventory(0)
		if (autoPull && isFormed()) refreshInputs()
	}

	override fun onScrewdriverClick(context: ExtendedUseOnContext): InteractionResult {
		if (!allowsManualSelection()) return InteractionResult.PASS
		if (!isRemote()) {
			setAutoPull(!autoPull)
			checkNotNull(context.getPlayer())
				.sendSystemMessage(Component.translatable(if (autoPull) "gtpm.machine.me.stocking_auto_pull_enabled" else "gtpm.machine.me.stocking_auto_pull_disabled"))
		}
		return InteractionResult.sidedSuccess(isRemote())
	}

	override fun attachConfigurators(panel: ConfiguratorPanel) {
		super.attachConfigurators(panel)
		if (!allowsManualSelection()) return
		val icon = GuiTextures.BUTTON_AUTO_PULL
		val toggle = IFancyConfiguratorButton.Toggle(
			icon.getSubTexture(0.0, 0.0, 1.0, 0.5),
			icon.getSubTexture(0.0, 0.5, 1.0, 0.5),
			::isAutoPull,
			{ event, enabled ->
				setAutoPull(enabled)
				event.stopImmediatePropagation()
				event.hasHandler = true
			},
		)
		toggle.setTooltipsSupplier({ ObjectList.of(Component.translatable("gtpm.gui.me_bus.auto_pull_button")) })
		panel.attachConfigurators(toggle, AutoStockingConfigurator(this))
	}

	override fun addedToController(controller: MultiblockControllerMachine, structureName: String) {
		super.addedToController(controller, structureName)
		if (!isRemote()) {
			controller.scheduleForNextServerTick(
				Runnable {
					if (!isFormed()) return@Runnable
					if (this is IMEStockingPart) validateConfig()
					refreshInputs()
				},
			)
		}
	}

	override fun updatePortColors(color: Int, notify: Boolean) {
		super.updatePortColors(color, notify)
		if (!notify || isRemote() || !isFormed() || this !is IMEStockingPart || isDistinct()) return
		validateConfig()
		if (isAutoPull()) refreshInputs()
	}

	override fun removedFromController(controller: MultiblockControllerMachine, structureName: String) {
		super.removedFromController(controller, structureName)
		if (!isRemote() && !isFormed() && stocking && isAutoPull()) getSlotList().clearInventory(0)
	}

	final override fun shouldSyncME(): Boolean = getOffsetTimer() % max(1, ticksPerCycle) == 0L && (!isAutoPull() || isFormed())

	final override fun updateInputs(grid: IGrid, network: MEStorage) {
		if (isAutoPull()) {
			if (!isFormed()) return
			refreshList(network)
			if (!stocking) super.updateInputs(grid, network)
			return
		}

		for (i in 0..<size()) {
			val slot = slot(i)
			val config = slot.getConfig()
			val available = config?.let { network.extract(it.what(), Long.MAX_VALUE, Actionable.SIMULATE, actionSource) } ?: 0L
			slot.setStock(if (config != null && available >= max(1, minStackSize)) GenericStack(config.what(), available) else null)
		}
	}

	@ServerFieldNormalizer(fieldName = ["minStackSize", "ticksPerCycle"])
	private fun positiveValue(value: Int): Int = max(1, value)

	override fun getMinStackSize(): Int = minStackSize

	override fun getTicksPerCycle(): Int = ticksPerCycle

	override fun setMinStackSize(minStackSize: Int) {
		this.minStackSize = max(1, minStackSize)
	}

	override fun setTicksPerCycle(ticksPerCycle: Int) {
		this.ticksPerCycle = max(1, ticksPerCycle)
	}

	override fun getStockingTarget(): StockingTarget = if (fluid) StockingTarget.FLUID else StockingTarget.ITEM

	fun testConfiguredInOtherPart(config: GenericStack?): Boolean {
		if (config == null || isDistinct()) return false
		val color = getPaintingColor()
		for (controller in getControllers()) {
			for (part in controller.getParts()) {
				if (part === this || part !is MEStockingInputPartMachine || !part.stocking || part.isDistinct()) continue
				val otherColor = part.getPaintingColor()
				// 未染色端口可参与任意颜色的配方，两边都染色且颜色不同时才隔离。
				if (color != -1 && otherColor != -1 && color != otherColor) continue
				if (part.getSlotList().hasStackInConfig(config, false)) return true
			}
		}
		return false
	}

	protected open fun accepts(key: AEKey): Boolean = if (fluid) key is AEFluidKey else key is AEItemKey

	protected open fun targetAmount(): Long = 1

	private fun refreshList(storage: MEStorage) {
		retained.clear()
		if (!stocking) {
			for (i in 0..<size()) {
				val slot = slot(i)
				val config = slot.getConfig()
				if (config == null) continue
				if (accepts(config.what()) && (
						slot.getStock() != null ||
							storage.extract(config.what(), 1, Actionable.SIMULATE, actionSource) > 0
						)
				) {
					retained.add(config.what())
					slot.setConfig(GenericStack(config.what(), targetAmount()))
				} else {
					slot.setConfig(null)
				}
			}
		}
		val limit = size() - retained.size
		if (limit == 0) return
		for (entry in storage.getAvailableStacks()) {
			val key = entry.key
			if (!accepts(key) || retained.contains(key) || entry.getLongValue() < max(1, minStackSize)) continue
			if (top.size() == limit && entry.getLongValue() <= top.first().amount()) continue
			val available = storage.extract(key, entry.getLongValue(), Actionable.SIMULATE, actionSource)
			if (available < max(1, minStackSize)) continue
			val candidate = GenericStack(key, available)
			if (stocking && testConfiguredInOtherPart(candidate)) continue
			if (top.size() == limit) {
				if (available <= top.first().amount()) continue
				top.dequeue()
			}
			top.enqueue(candidate)
		}
		val count = top.size()
		for (i in count - 1 downTo 0) sorted[i] = top.dequeue()
		var index = 0
		for (i in 0..<size()) {
			val slot = slot(i)
			if (!stocking && (slot.getConfig() != null || slot.getStock() != null)) continue
			val candidate = if (index < count) sorted[index++] else null
			slot.setConfig(if (candidate == null) null else GenericStack(candidate.what(), targetAmount()))
			if (stocking) slot.setStock(candidate)
		}
	}
}
