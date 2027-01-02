package com.modularmc.gtpm.integration.ae2.slot

import net.neoforged.neoforge.transfer.item.ItemResource

import appeng.api.stacks.AEItemKey
import appeng.api.stacks.GenericStack

open class ExportOnlyAEItemSlot : ExportOnlyAESlot<ItemResource> {
	constructor() : super()

	constructor(config: GenericStack?, stock: GenericStack?) : super(config, stock)

	override fun getResource(index: Int): ItemResource =
		if (getAmountAsLong(index) == 0L) ItemResource.EMPTY else (stock?.what() as? AEItemKey)?.toResource() ?: ItemResource.EMPTY

	override fun copy(): ExportOnlyAEItemSlot = ExportOnlyAEItemSlot(
		config?.let { ExportOnlyAESlot.copy(it) },
		stock?.let { ExportOnlyAESlot.copy(it) },
	)
}
