package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler

import net.minecraft.world.inventory.AbstractContainerMenu
import net.neoforged.neoforge.transfer.RangedResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.transfer.item.CarriedSlotWrapper

/** 模拟匹配时，仅不消耗的配方输入可以使用这些槽位。*/
class PatternCatalystItems : NotifiableItemStackHandler(9, IO.IN, IO.NONE) {
	fun click(menu: AbstractContainerMenu, index: Int) {
		val cursor = CarriedSlotWrapper.of(menu)
		val slot = RangedResourceHandler.ofSingleIndex(storage, index)
		if (menu.carried.isEmpty) {
			ResourceHandlerUtil.move(slot, cursor, { true }, Int.MAX_VALUE, null)
		} else {
			ResourceHandlerUtil.move(cursor, slot, { true }, menu.carried.count, null)
		}
	}

	override fun catalystsOnly(): Boolean = true
}
