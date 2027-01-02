package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.transfer.CombinedBulkResourceHandler

import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource

import java.util.function.Supplier

open class ExportOnlyAEFluidList @JvmOverloads constructor(machine: MetaMachine, slots: Int, slotFactory: Supplier<ExportOnlyAEFluidSlot> = Supplier { ExportOnlyAEFluidSlot() }) :
	NotifiableFluidTank(0, 0, IO.IN, IO.NONE),
	IConfigurableSlotList {
	@SaveField
	@SyncToClient
	@JvmField
	protected val inventory = Array(slots) { slotFactory.get() }

	fun getInventory(): Array<ExportOnlyAEFluidSlot> = inventory

	private val stock = CombinedBulkResourceHandler<FluidResource>(inventory.asList())

	init {
		for (slot in inventory) slot.setOnContentsChanged(::onContentsChanged)
	}

	override fun recipeStorage(): ResourceHandler<FluidResource> = stock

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
}
