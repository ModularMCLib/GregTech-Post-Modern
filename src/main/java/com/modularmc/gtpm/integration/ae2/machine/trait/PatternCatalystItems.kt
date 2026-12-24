package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler

/** 模拟匹配时，仅不消耗的配方输入可以使用这些槽位。*/
class PatternCatalystItems : NotifiableItemStackHandler(9, IO.IN, IO.NONE) {
	override fun catalystsOnly(): Boolean = true
}
