package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.crafting.SizedIngredient

import java.util.function.Supplier

open class ExportOnlyAEItemList @JvmOverloads constructor(slots: Int, slotFactory: Supplier<ExportOnlyAEItemSlot> = Supplier { ExportOnlyAEItemSlot() }) :
	NotifiableItemStackHandler(0, IO.IN, IO.NONE),
	IConfigurableSlotList {
	@SaveField
	@SyncToClient
	@JvmField
	protected var inventory = Array(slots) { slotFactory.get() }

	fun getInventory(): Array<ExportOnlyAEItemSlot> = inventory

	private var itemHandler: CustomItemStackHandler? = null

	init {
		for (slot in inventory) {
			slot.setOnContentsChanged(Runnable { this.onContentsChanged() })
		}
	}

	val handler: CustomItemStackHandler
		get() {
			if (this.itemHandler == null) {
				this.itemHandler = ItemStackHandlerDelegate(inventory)
			}
			return itemHandler!!
		}

	override fun getSlotLimit(slot: Int): Int = Int.MAX_VALUE

	override fun getSlots(): Int = inventory.size

	override fun setStackInSlot(slot: Int, stack: ItemStack) {
		// 只读槽位，不接受这一操作。
	}

	override fun getStackInSlot(slot: Int): ItemStack {
		if (slot >= 0 && slot < inventory.size) {
			return this.inventory[slot].getStackInSlot(0)
		}
		return ItemStack.EMPTY
	}

	override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack = stack

	override fun extractItemInternal(slot: Int, amount: Int, simulate: Boolean): ItemStack {
		if (slot >= 0 && slot < inventory.size) {
			return this.inventory[slot].extractItem(0, amount, simulate)
		}
		return ItemStack.EMPTY
	}

	override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<SizedIngredient>, simulate: Boolean): MutableList<SizedIngredient> = handleRecipe(io, recipe, left, simulate, this.handlerIO, this.handler)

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

	private class ItemStackHandlerDelegate(private val inventory: Array<ExportOnlyAEItemSlot>) : CustomItemStackHandler() {
		override fun getSlots(): Int = inventory.size

		override fun getStackInSlot(slot: Int): ItemStack = inventory[slot].getStackInSlot(0)

		override fun setStackInSlot(slot: Int, stack: ItemStack) {
			// 只读槽位，不接受这一操作。
		}

		override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack = stack

		override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack {
			if (amount == 0) return ItemStack.EMPTY
			validateSlotIndex(slot)
			return inventory[slot].extractItem(0, amount, simulate)
		}

		override fun validateSlotIndex(slot: Int) {
			if (slot < 0 || slot >= getSlots()) {
				throw RuntimeException(
					"Slot " + slot + " not in valid range - [0," + getSlots() + ")",
				)
			}
		}

		override fun getSlotLimit(slot: Int): Int = Int.MAX_VALUE

		override fun isItemValid(slot: Int, stack: ItemStack): Boolean = false
	}
}
