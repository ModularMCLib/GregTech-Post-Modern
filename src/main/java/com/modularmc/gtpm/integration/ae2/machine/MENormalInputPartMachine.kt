package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator
import com.modularmc.gtpm.api.machine.fancyconfigurator.DistinctPartConfigurator
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.data.datacomponents.AEInputConfigCopyData
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour
import com.modularmc.gtpm.integration.ae2.gui.element.MEInputPage
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart
import com.modularmc.gtpm.integration.ae2.slot.*
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot.Companion.copy

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack

import appeng.api.networking.IGrid
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.GenericStack
import appeng.api.storage.MEStorage
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.function.Supplier
import kotlin.math.min

@TransVariants(
	keyPrefix = "gtpm",
	value = [
		Variant(
			id = "gui.me_request.crafting",
			source = "In stock %s   Crafting %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "现有 %s   合成中 %s")],
		), Variant(
			id = "gui.me_request.remaining",
			source = "In stock %s   Missing %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "现有 %s   还缺 %s")],
		), Variant(
			id = "gui.config_slot",
			source = "§fConfig Slot§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§f配置槽位§r")],
		), Variant(
			id = "gui.config_slot.amount",
			source = "Amount",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "数量")],
		), Variant(
			id = "gui.config_slot.auto_pull_managed",
			source = "§4Disabled:§7 Managed by Auto-Pull",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§4禁用：§7由ME自动拉取管理")],
		), Variant(
			id = "gui.config_slot.remove",
			source = "§7Right click to §4clear§7 config slot.§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7右击§4清除§7配置槽位。§r")],
		), Variant(
			id = "gui.config_slot.scroll",
			source = "§7Scroll wheel to §achange§7 config amount.§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7使用滚轮§a切换§7配置数。§r")],
		), Variant(
			id = "gui.config_slot.set",
			source = "§7Click to §bset/select§7 config slot.§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7点击§b设置/选择§7配置槽位。§r")],
		), Variant(
			id = "gui.config_slot.set_only",
			source = "§7Click to §bset§7 config slot.§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7点击§b设置§7配置槽位。§r")],
		), Variant(
			id = "machine.me.import_copy_settings",
			source = "Saved settings to Data Stick",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已将设置保存到闪存")],
		), Variant(
			id = "machine.me.import_paste_settings",
			source = "Applied settings from Data Stick",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已从闪存应用设置")],
		),
	],
)
abstract class MENormalInputPartMachine @JvmOverloads protected constructor(info: BlockEntityCreationInfo, @JvmField protected val fluid: Boolean, @JvmField protected val stocking: Boolean, size: Int, requestCrafting: Boolean = false) :
	MEInputPartMachine(info, requestCrafting),
	IDataStickInteractable,
	IDistinctPart {
	@SaveField
	private val inventory: ExportOnlyAEItemList?

	@SaveField
	private val tank: ExportOnlyAEFluidList?

	@SaveField
	@SyncBoth
	private var isDistinct = false
	private val slots: IConfigurableSlotList

	open fun getSlotList(): IConfigurableSlotList = slots

	fun isFluid(): Boolean = fluid

	fun isStocking(): Boolean = stocking

	override fun isDistinct(): Boolean = isDistinct

	fun requesting(index: Int): Boolean = (requestMask and (1 shl index)) != 0

	@SyncToClient
	private var requestMask = 0

	init {
		if (fluid) {
			tank = attachTrait<ExportOnlyAEFluidList>(
				if (stocking) {
					NetworkFluids(this, size)
				} else {
					ExportOnlyAEFluidList(
						this,
						size,
					)
				},
			)
			inventory = null
			this.slots = tank
		} else {
			inventory =
				attachTrait<ExportOnlyAEItemList>(if (stocking) NetworkItems(size) else ExportOnlyAEItemList(size))
			tank = null
			this.slots = inventory
		}
	}

	override fun onLoad() {
		super.onLoad()
		getHandlerList().setDistinct(isDistinct)
		if (stocking && !isRemote()) clearView()
	}

	override fun setOnline(online: Boolean) {
		super.setOnline(online)
		if (online) return
		requestMask = 0
		if (stocking && !isRemote()) clearView()
	}

	private fun clearView() {
		for (i in 0..<size()) slot(i).setStock(null)
	}

	override fun setDistinct(distinct: Boolean) {
		isDistinct = distinct
		getHandlerList().setDistinctAndNotify(isDistinct)
		if (!isRemote() && !isDistinct && this is IMEStockingPart) validateConfig()
	}

	@ServerFieldChangeListener(fieldName = ["isDistinct"])
	private fun onDistinctChanged(previous: Boolean, current: Boolean) {
		setDistinct(current)
	}

	fun size(): Int = slots.getConfigurableSlots()

	fun slot(i: Int): ExportOnlyAESlot = slots.getConfigurableSlot(i) as ExportOnlyAESlot

	open fun isAutoPull(): Boolean = false

	override fun updateInputs(grid: IGrid, network: MEStorage) {
		var mask = 0
		for (i in 0..<size()) {
			val slot = slot(i)
			replenish(network, slot)
			if (requestMissing(slot, grid)) mask = mask or (1 shl i)
		}
		requestMask = mask
	}

	override fun onMachineDestroyed() {
		val grid = getMainNode().getGrid()
		if (!stocking && grid != null) {
			for (i in 0..<size()) {
				val slot = slot(i)
				slot.getStock()?.let { returnToNetwork(grid.storageService.inventory, slot, it) }
			}
		}
		super.onMachineDestroyed()
	}

	final override fun onDataStickShiftUse(player: Player, dataStick: ItemStack): InteractionResult {
		if (!isRemote()) {
			dataStick.set<AEInputConfigCopyData>(GTDataComponents.AE_INPUT_CONFIG_COPY_DATA, writeConfigData())
			dataStick.set<Component>(
				DataComponents.CUSTOM_NAME,
				Component.translatable(if (fluid) FLUID_CONFIG_DATA_NAME_KEY else ITEM_CONFIG_DATA_NAME_KEY),
			)
			player.sendSystemMessage(Component.translatable("gtpm.machine.me.import_copy_settings"))
		}
		return InteractionResult.SUCCESS
	}

	final override fun onDataStickUse(player: Player, dataStick: ItemStack): InteractionResult {
		val data = dataStick.get<AEInputConfigCopyData>(GTDataComponents.AE_INPUT_CONFIG_COPY_DATA)
		if (data == null) {
			return InteractionResult.PASS
		}

		if (!isRemote()) {
			readConfigData(data)
			this.updateInventorySubscription()
			player.sendSystemMessage(Component.translatable("gtpm.machine.me.import_paste_settings"))
		}
		return InteractionResult.sidedSuccess(isRemote())
	}

	protected open fun writeConfigData(): AEInputConfigCopyData {
		val stacks = ObjectArrayList<GenericStack?>(size())
		if (!isAutoPull()) for (i in 0..<size()) stacks.add(slot(i).getConfig())
		val circuit = IntCircuitBehaviour.getCircuitConfiguration(circuitInventory.getStackInSlot(0)).toByte()
		return AEInputConfigCopyData(stacks, circuit, isDistinct(), isAutoPull())
	}

	protected open fun applyPullMode(automatic: Boolean): Boolean = automatic == isAutoPull()

	protected open fun readConfigData(data: AEInputConfigCopyData) {
		if (data.stacks.size > size()) return
		for (stack in data.stacks) {
			if (stack == null) continue
			if (stack.amount() <= 0 || stack.amount() > Int.MAX_VALUE || !(if (fluid) stack.what() is AEFluidKey else stack.what() is AEItemKey)) return
		}
		if (!applyPullMode(data.autoPull)) return
		if (!isAutoPull()) {
			for (i in 0..<size()) {
				slot(i).setConfig(if (i < data.stacks.size) data.stacks.get(i) else null)
				if (stocking) slot(i).setStock(null)
			}
		}
		if (isCircuitSlotEnabled()) {
			circuitInventory.setStackInSlot(
				0,
				IntCircuitBehaviour.stack(data.ghostCircuit.toInt()),
			)
		}
		setDistinct(data.distinctBuses)
	}

	private fun editable(i: Int): Boolean = i >= 0 && i < size() && !isAutoPull()

	private fun mark(i: Int, key: AEKey?, count: Int) {
		if (!editable(i) || (key != null && count < 1)) return
		val stack = if (key == null) null else GenericStack(key, (if (stocking) 1 else count).toLong())
		if (stocking && stack != null) {
			for (j in 0..<size()) {
				if (j != i && stack.what().matches(slot(j).getConfig())) return
			}
			if (this is IMEStockingPart && testConfiguredInOtherPart(stack)) return
		}
		slot(i).setConfig(stack)
		if (stocking) slot(i).setStock(null)
	}

	@RPCMethod
	fun setMEItemConfig(i: Int, stack: ItemStack) {
		if (!fluid) mark(i, if (stack.isEmpty()) null else AEItemKey.of(stack), stack.getCount())
	}

	@RPCMethod
	fun setMEFluidConfig(i: Int, stack: FluidStack) {
		if (fluid) mark(i, if (stack.isEmpty()) null else AEFluidKey.of(stack), stack.getAmount())
	}

	@RPCMethod
	fun setMEConfigAmount(i: Int, expected: AEKey, amount: Int) {
		if (!editable(i) || stocking || amount < 1) return
		val slot = slot(i)
		if (slot.getConfig() != null && expected.matches(slot.getConfig())) {
			slot.setConfig(GenericStack(expected, amount.toLong()))
		}
	}

	@RPCMethod
	fun pickupMEItemConfigStock(sender: RPCSender, i: Int, expected: ItemStack) {
		val player = sender.asPlayer() ?: return
		if (fluid || stocking || !editable(i) || !player.containerMenu.getCarried().isEmpty()) return
		val stock = slot(i).getStock()
		if (stock == null || stock.what() != AEItemKey.of(expected)) return
		val count = min(stock.amount(), expected.getMaxStackSize().toLong()).toInt()
		player.containerMenu.setCarried((stock.what() as AEItemKey).toStack(count))
		slot(i).setStock(if (count.toLong() == stock.amount()) null else ExportOnlyAESlot.copy(stock, stock.amount() - count))
	}

	@RPCMethod
	fun clickFluidHatchSlot(sender: RPCSender, i: Int, shiftDown: Boolean) {
		if (tank == null || stocking || !editable(i)) return
		FluidContainerSlotInteraction(tank.getStorages()[i], true, false).click(sender.asPlayer(), shiftDown)
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement = MEInputPage(this, shell)

	override fun getPageWidth(): Int = if (size() == CONFIG_SIZE) 150 else 168

	override fun getPageHeight(): Int = 88

	override fun attachConfigurators(panel: ConfiguratorPanel) {
		super<MEInputPartMachine>.attachConfigurators(panel)
		DistinctPartConfigurator.attachConfigurators(panel, this)
		if (isCircuitSlotEnabled()) panel.attachConfigurators(CircuitFancyConfigurator(this))
	}

	private fun activeStorage(): MEStorage? = if (isOnline()) getMainNode().grid?.storageService?.inventory else null

	private inner class NetworkItems(slots: Int) : ExportOnlyAEItemList(slots, Supplier { NetworkItemSlot() }) {
		public override fun isAutoPull(): Boolean = this@MENormalInputPartMachine.isAutoPull()

		public override fun isStocking(): Boolean = true

		override fun hasStackInConfig(stack: GenericStack?, checkExternal: Boolean): Boolean {
			val inThisBus = super.hasStackInConfig(stack, false)
			if (inThisBus) return true
			if (checkExternal) {
				return this@MENormalInputPartMachine is IMEStockingPart &&
					(this@MENormalInputPartMachine as IMEStockingPart).testConfiguredInOtherPart(stack)
			}
			return false
		}
	}

	private inner class NetworkItemSlot : ExportOnlyAEItemSlot {
		constructor() : super()

		constructor(config: GenericStack?, stock: GenericStack?) : super(config, stock)

		override fun extractAmount(amount: Long, simulate: Boolean): Long {
			val network = activeStorage() ?: return 0
			return extractFromNetwork(network, actionSource, amount, simulate)
		}

		public override fun copy(): NetworkItemSlot = NetworkItemSlot(
			config?.let(ExportOnlyAESlot::copy),
			stock?.let(ExportOnlyAESlot::copy),
		)
	}

	private inner class NetworkFluids(holder: MetaMachine, slots: Int) : ExportOnlyAEFluidList(holder, slots, Supplier { NetworkFluidSlot() }) {
		public override fun isAutoPull(): Boolean = this@MENormalInputPartMachine.isAutoPull()

		public override fun isStocking(): Boolean = true

		override fun hasStackInConfig(stack: GenericStack?, checkExternal: Boolean): Boolean {
			val inThisHatch = super.hasStackInConfig(stack, false)
			if (inThisHatch) return true
			if (checkExternal) {
				return this@MENormalInputPartMachine is IMEStockingPart &&
					(this@MENormalInputPartMachine as IMEStockingPart).testConfiguredInOtherPart(stack)
			}
			return false
		}
	}

	private inner class NetworkFluidSlot : ExportOnlyAEFluidSlot {
		constructor() : super()

		constructor(config: GenericStack?, stock: GenericStack?) : super(config, stock)

		public override fun copy(): ExportOnlyAEFluidSlot = NetworkFluidSlot(
			config?.let(ExportOnlyAESlot::copy),
			stock?.let(ExportOnlyAESlot::copy),
		)

		override fun extractAmount(amount: Long, simulate: Boolean): Long {
			val network = activeStorage() ?: return 0
			return extractFromNetwork(network, actionSource, amount, simulate)
		}
	}

	companion object {
		const val CONFIG_SIZE: Int = 16

		@field:Trans(
			source = "§oME Input Hatch Configuration Data",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§oME输入仓配置数据")],
		)
		private const val FLUID_CONFIG_DATA_NAME_KEY = "gtpm.machine.me.fluid_import.data_stick.name"

		@field:Trans(
			source = "§oME Input Bus Configuration Data",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§oME输入总线配置数据")],
		)
		private const val ITEM_CONFIG_DATA_NAME_KEY = "gtpm.machine.me.item_import.data_stick.name"
	}
}
