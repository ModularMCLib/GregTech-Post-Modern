package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.transfer.fluid.IFluidHandlerModifiable
import com.modularmc.gtpm.integration.ae2.utils.AEUtil

import com.modularmc.mmclutils.utils.MathUtils

import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.IFluidTank
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.GenericStack

open class ExportOnlyAEFluidSlot :
	ExportOnlyAESlot,
	IFluidHandlerModifiable,
	IFluidTank {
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

	override fun getFluid(): FluidStack = stock?.let(AEUtil::toFluidStack) ?: FluidStack.EMPTY

	override fun isFluidValid(stack: FluidStack): Boolean = false

	override fun getFluidAmount(): Int = MathUtils.saturatedCast(stock?.amount() ?: 0L)

	override fun getCapacity(): Int {
		// Its capacity is always 0.
		return 0
	}

	override fun getTanks(): Int = 0

	override fun getFluidInTank(tank: Int): FluidStack = getFluid()

	override fun setFluidInTank(tank: Int, stack: FluidStack) {}

	override fun getTankCapacity(tank: Int): Int = 0

	override fun isFluidValid(tank: Int, stack: FluidStack): Boolean = false

	override fun fill(resource: FluidStack, action: FluidAction): Int = 0

	override fun supportsFill(tank: Int): Boolean = false

	override fun drain(resource: FluidStack, action: FluidAction): FluidStack {
		if (FluidStack.isSameFluid(this.getFluid(), resource)) {
			return this.drain(resource.getAmount(), action)
		}
		return FluidStack.EMPTY
	}

	override fun drain(maxDrain: Int, action: FluidAction): FluidStack {
		if (maxDrain <= 0) return FluidStack.EMPTY
		val key = stock?.what() as? AEFluidKey ?: return FluidStack.EMPTY
		val taken = extractAmount(maxDrain.toLong(), action.simulate()).toInt()
		return if (taken == 0) FluidStack.EMPTY else key.toStack(taken)
	}

	override fun supportsDrain(tank: Int): Boolean = tank == 0

	fun onContentsChanged() {
		onContentsChanged.run()
	}

	override fun copy(): ExportOnlyAEFluidSlot = ExportOnlyAEFluidSlot(
		config?.let(ExportOnlyAESlot::copy),
		stock?.let(ExportOnlyAESlot::copy),
	)
}
