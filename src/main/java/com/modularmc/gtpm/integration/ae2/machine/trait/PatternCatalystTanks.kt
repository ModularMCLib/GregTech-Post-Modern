package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank

import net.neoforged.neoforge.fluids.FluidType

/** 在样板槽编辑器显示的独立催化剂槽，不参与普通流体扣料。*/
class PatternCatalystTanks : NotifiableFluidTank(9, 64L * FluidType.BUCKET_VOLUME, IO.IN, IO.NONE) {
	@SyncToClient
	private val visibleTanks: Array<CustomFluidTank>

	init {
		visibleTanks = getStorages()
	}

	override fun catalystsOnly(): Boolean = true
}
