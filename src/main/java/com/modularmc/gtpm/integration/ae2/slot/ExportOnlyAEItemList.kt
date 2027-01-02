package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.transfer.CombinedBulkResourceHandler

import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource

import java.util.function.Supplier

open class ExportOnlyAEItemList @JvmOverloads constructor(slots: Int, slotFactory: Supplier<ExportOnlyAEItemSlot> = Supplier { ExportOnlyAEItemSlot() }) :
	NotifiableItemStackHandler(0, IO.IN, IO.NONE),
	IConfigurableSlotList {
	@SaveField
	@SyncToClient
	@JvmField
	protected val inventory = Array(slots) { slotFactory.get() }

	fun getInventory(): Array<ExportOnlyAEItemSlot> = inventory

	private val stock = CombinedBulkResourceHandler<ItemResource>(inventory.asList())

	init {
		for (slot in inventory) slot.setOnContentsChanged(::onContentsChanged)
	}

	override fun recipeStorage(): ResourceHandler<ItemResource> = stock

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
}
