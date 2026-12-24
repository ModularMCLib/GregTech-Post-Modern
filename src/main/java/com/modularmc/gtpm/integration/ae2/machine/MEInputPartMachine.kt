package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.config.GTPMConfigHolder
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.machine.trait.MEStockRequests
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot

import net.minecraft.world.item.ItemStack

import appeng.api.config.Actionable
import appeng.api.networking.IGrid
import appeng.api.stacks.GenericStack
import appeng.api.storage.MEStorage

/** 输入舱室持有自己的电路槽，无需为总线库存或侧面过滤分配空间。*/
abstract class MEInputPartMachine protected constructor(info: BlockEntityCreationInfo, requestCrafting: Boolean) :
	MEPartMachine(info, IO.IN),
	IGridConnectedMachine,
	IHasCircuitSlot {
	@SaveField
	@SyncToClient
	@JvmField
	protected var circuitSlotEnabled: Boolean = true

	@SaveField
	@JvmField
	protected val circuitInventory: NotifiableItemStackHandler

	private val requests: MEStockRequests?

	init {
		circuitInventory = createCircuitSlot(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit)
		requests = if (requestCrafting) MEStockRequests() else null
	}

	override fun isCircuitSlotEnabled(): Boolean = circuitSlotEnabled

	override fun getCircuitInventory(): NotifiableItemStackHandler = circuitInventory

	fun canRequestCrafting(): Boolean = requests != null

	final override fun autoIO() {
		if (shouldSyncME()) refreshInputs()
	}

	protected fun refreshInputs() {
		if (!isWorkingEnabled() || !updateMEStatus()) return
		val grid = getMainNode().getGrid()
		if (grid == null) return
		updateInputs(grid, grid.getStorageService().getInventory())
		if (requests != null) requests.update(checkNotNull(getLevel()), grid.getCraftingService(), actionSource)
	}

	protected abstract fun updateInputs(grid: IGrid, network: MEStorage)

	/** 槽位先取用现有库存，再汇总剩余的缺货量。*/
	protected fun requestMissing(slot: ExportOnlyAESlot, grid: IGrid): Boolean {
		if (requests == null) return false
		val missing = slot.requestStack()
		if (missing == null || missing.amount() <= 0) return false
		requests.add(missing.what(), missing.amount())
		return grid.getCraftingService().isRequesting(missing.what())
	}

	override fun setOnline(online: Boolean) {
		super.setOnline(online)
		if (!online && requests != null) requests.cancel()
	}

	override fun onUnload() {
		if (requests != null) requests.cancel()
		super.onUnload()
	}

	protected fun replenish(network: MEStorage, slot: ExportOnlyAESlot) {
		val excess = slot.exceedStack()
		if (excess != null) {
			returnToNetwork(network, slot, excess)
			return
		}
		val request = slot.requestStack()
		if (request == null || request.amount() <= 0) return
		val extracted = network.extract(request.what(), request.amount(), Actionable.MODULATE, actionSource)
		if (extracted > 0) {
			val stock = slot.getStock()
			slot.setStock(GenericStack(request.what(), extracted + (if (stock == null) 0 else stock.amount())))
		}
	}

	protected fun returnToNetwork(storage: MEStorage, slot: ExportOnlyAESlot, excess: GenericStack) {
		val inserted = storage.insert(excess.what(), excess.amount(), Actionable.MODULATE, actionSource)
		if (inserted <= 0) return
		val left = checkNotNull(slot.getStock()).amount() - inserted
		slot.setStock(if (left > 0) GenericStack(excess.what(), left) else null)
	}

	override fun addedToController(controller: MultiblockControllerMachine, structureName: String) {
		if (!controller.allowCircuitSlots()) {
			if (!GTPMConfigHolder.INSTANCE.machines.ghostCircuit) circuitInventory.dropInventoryInWorld()
			circuitInventory.setStackInSlot(0, ItemStack.EMPTY)
			circuitSlotEnabled = false
		}
		super.addedToController(controller, structureName)
	}

	override fun removedFromController(controller: MultiblockControllerMachine, structureName: String) {
		super.removedFromController(controller, structureName)
		circuitSlotEnabled = getControllers().all { it.allowCircuitSlots() }
	}
}
