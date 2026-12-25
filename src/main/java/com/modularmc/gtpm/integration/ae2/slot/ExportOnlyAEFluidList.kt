package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank

import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

import java.util.function.Supplier

open class ExportOnlyAEFluidList @JvmOverloads constructor(machine: MetaMachine, slots: Int, slotFactory: Supplier<ExportOnlyAEFluidSlot> = Supplier { ExportOnlyAEFluidSlot() }) :
	NotifiableFluidTank(slots, 0, IO.IN),
	IConfigurableSlotList {
	@SaveField
	@SyncToClient
	@JvmField
	protected var inventory = Array(slots) { slotFactory.get() }

	fun getInventory(): Array<ExportOnlyAEFluidSlot> = inventory

	init {
		for (i in inventory.indices) {
			inventory[i].setOnContentsChanged(::onContentsChanged)
			storages[i] = FluidStorageDelegate(inventory[i])
		}
	}

	override fun fill(resource: FluidStack, action: FluidAction): Int = 0

	override fun supportsFill(tank: Int): Boolean = false

	override fun drainInternal(maxDrain: Int, action: FluidAction): FluidStack {
		var maxDrain = maxDrain
		if (maxDrain == 0) {
			return FluidStack.EMPTY
		}
		var totalDrained: FluidStack? = null
		for (tank in inventory) {
			if (totalDrained == null || totalDrained.isEmpty()) {
				totalDrained = tank.drain(maxDrain, action)
				if (totalDrained.isEmpty()) {
					totalDrained = null
				} else {
					maxDrain -= totalDrained.getAmount()
				}
			} else {
				val copy = totalDrained.copy()
				copy.setAmount(maxDrain)
				val drain = tank.drain(copy, action)
				totalDrained.grow(drain.getAmount())
				maxDrain -= drain.getAmount()
			}
			if (maxDrain <= 0) break
		}
		return if (totalDrained == null) FluidStack.EMPTY else totalDrained
	}

	override fun extractBulk(demands: List<Content>, simulate: Boolean): List<Content> {
		if (!simulate) beginTransfer()
		try {
			return ExportOnlyAESlot.extractBulk(inventory, demands, simulate)
		} finally {
			if (!simulate) endTransfer()
		}
	}

	override fun getConfigurableSlot(index: Int): IConfigurableSlot = inventory[index]

	override fun getConfigurableSlots(): Int = inventory.size

	open fun isAutoPull(): Boolean = false

	open fun isStocking(): Boolean = false

	fun ownsSlot(testSlot: ExportOnlyAEFluidSlot): Boolean {
		for (tank in inventory) {
			if (tank === testSlot) {
				return true
			}
		}
		return false
	}

	private class FluidStorageDelegate(private val slot: ExportOnlyAEFluidSlot) : CustomFluidTank(0) {
		override fun getFluid(): FluidStack = slot.getFluid()

		override fun drain(maxDrain: Int, action: FluidAction): FluidStack = slot.drain(maxDrain, action)

		override fun drain(resource: FluidStack, action: FluidAction): FluidStack = slot.drain(resource, action)

		override fun fill(resource: FluidStack, action: FluidAction): Int = 0

		override fun supportsFill(tank: Int): Boolean = false
	}
}
