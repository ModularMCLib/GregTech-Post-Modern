package com.modularmc.gtpm.api.misc.forge

import com.modularmc.gtpm.api.capability.IThermalFluidHandlerItemStack
import com.modularmc.gtpm.common.data.GTDataComponents

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack

class CreativeFluidHandlerItemStack(container: ItemStack, capacity: Int) :
	FluidHandlerItemStack(GTDataComponents.FLUID_CONTENT, container, capacity),
	IThermalFluidHandlerItemStack {
	override fun drain(resource: FluidStack, action: FluidAction): FluidStack {
		val contained = fluid
		if (!contained.isEmpty && FluidStack.isSameFluidSameComponents(resource, contained)) {
			return if (capacity == Int.MAX_VALUE) {
				resource.copy()
			} else {
				resource.copyWithAmount(minOf(resource.amount, capacity))
			}
		}
		return FluidStack.EMPTY
	}

	override fun fill(resource: FluidStack, doFill: FluidAction): Int = resource.amount

	override fun drain(maxDrain: Int, action: FluidAction): FluidStack {
		val contained = fluid
		if (contained.isEmpty || maxDrain <= 0) return FluidStack.EMPTY
		return contained.copyWithAmount(minOf(maxDrain, capacity))
	}

	override fun canFillFluidType(fluid: FluidStack): Boolean = true

	override fun getMaxFluidTemperature(): Int = Int.MAX_VALUE

	override fun isGasProof(): Boolean = true

	override fun isAcidProof(): Boolean = true

	override fun isCryoProof(): Boolean = true

	override fun isPlasmaProof(): Boolean = true
}
