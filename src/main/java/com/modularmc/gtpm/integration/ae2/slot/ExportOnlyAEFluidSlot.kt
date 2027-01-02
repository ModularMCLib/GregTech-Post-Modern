package com.modularmc.gtpm.integration.ae2.slot

import net.neoforged.neoforge.transfer.fluid.FluidResource

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.GenericStack

open class ExportOnlyAEFluidSlot : ExportOnlyAESlot<FluidResource> {
	constructor() : super()

	constructor(config: GenericStack?, stock: GenericStack?) : super(config, stock)

	override fun getResource(index: Int): FluidResource =
		if (getAmountAsLong(index) == 0L) FluidResource.EMPTY else (stock?.what() as? AEFluidKey)?.toResource() ?: FluidResource.EMPTY

	override fun copy(): ExportOnlyAEFluidSlot = ExportOnlyAEFluidSlot(
		config?.let { ExportOnlyAESlot.copy(it) },
		stock?.let { ExportOnlyAESlot.copy(it) },
	)
}
