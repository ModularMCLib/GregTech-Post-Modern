package com.modularmc.gtpm.integration.ae2.slot

import appeng.api.stacks.GenericStack

interface IConfigurableSlotList {
	fun getConfigurableSlot(index: Int): IConfigurableSlot

	fun getConfigurableSlots(): Int

	fun hasStackInConfig(stack: GenericStack?, checkExternal: Boolean): Boolean {
		if (stack == null || stack.amount() <= 0) return false
		for (i in 0..<getConfigurableSlots()) {
			val slot = getConfigurableSlot(i)
			val config = slot.getConfig()
			if (config != null && config.what() == stack.what()) {
				return true
			}
		}
		return false
	}

	fun clearInventory(startIndex: Int) {
		for (i in startIndex..<getConfigurableSlots()) {
			val slot = getConfigurableSlot(i)
			slot.setConfig(null)
			slot.setStock(null)
		}
	}
}
