package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.integration.ae2.utils.AEUtil

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.items.IItemHandlerModifiable

import appeng.api.stacks.AEItemKey
import appeng.api.stacks.GenericStack

open class ExportOnlyAEItemSlot :
	ExportOnlyAESlot,
	IItemHandlerModifiable {
	constructor() : super()

	constructor(config: GenericStack?, stock: GenericStack?) : super(config, stock)

	override fun setConfig(value: GenericStack?) {
		if (config == value) return
		config = value
		onContentsChanged()
	}

	public override fun addStack(stack: GenericStack) {
		stock = stock?.let { GenericStack.sum(it, stack) } ?: stack
		onContentsChanged()
	}

	override fun setStock(value: GenericStack?) {
		if (stock == value) return
		stock = value
		onContentsChanged()
	}

	override fun getSlots(): Int = 1

	override fun setStackInSlot(slot: Int, stack: ItemStack) {
		// 只读槽位，不接受这一操作。
	}

	override fun getStackInSlot(slot: Int): ItemStack = if (slot == 0) stock?.let(AEUtil::toItemStack) ?: ItemStack.EMPTY else ItemStack.EMPTY

	override fun getSlotLimit(slot: Int): Int = Int.MAX_VALUE

	override fun isItemValid(slot: Int, stack: ItemStack): Boolean = false

	override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack = stack

	override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack {
		if (slot != 0 || amount <= 0) return ItemStack.EMPTY
		val key = stock?.what() as? AEItemKey ?: return ItemStack.EMPTY
		val taken = extractAmount(amount.toLong(), simulate).toInt()
		return if (taken == 0) ItemStack.EMPTY else key.toStack(taken)
	}

	fun onContentsChanged() {
		onContentsChanged.run()
	}

	override fun copy(): ExportOnlyAEItemSlot = ExportOnlyAEItemSlot(
		config?.let(ExportOnlyAESlot::copy),
		stock?.let(ExportOnlyAESlot::copy),
	)
}
