package com.modularmc.gtpm.api.misc.forge

import com.modularmc.gtpm.api.capability.IThermalFluidHandlerItemStack

import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.transfer.InfiniteResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

import java.util.Objects

class CreativeFluidHandlerItemStack(fluid: FluidResource, private val capacity: Long) :
	InfiniteResourceHandler<FluidResource>(fluid),
	IThermalFluidHandlerItemStack {
	override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int {
		Objects.checkIndex(index, size())
		TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
		return 0
	}

	override fun extract(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int =
		minOf(capacity, super.extract(index, resource, amount, transaction).toLong()).toInt()

	override fun getCapacityAsLong(index: Int, resource: FluidResource): Long =
		if (resource.isEmpty || isValid(index, resource)) getAmountAsLong(index) else 0

	override fun getAmountAsLong(index: Int): Long {
		Objects.checkIndex(index, size())
		return capacity
	}

	override fun canFillFluidType(fluid: FluidStack): Boolean = false

	override fun getMaxFluidTemperature(): Int = Int.MAX_VALUE

	override fun isGasProof(): Boolean = true

	override fun isAcidProof(): Boolean = true

	override fun isCryoProof(): Boolean = true

	override fun isPlasmaProof(): Boolean = true
}
