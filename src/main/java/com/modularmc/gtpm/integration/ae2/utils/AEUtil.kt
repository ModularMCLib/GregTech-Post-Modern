package com.modularmc.gtpm.integration.ae2.utils

import com.modularmc.mmclutils.utils.MathUtils

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.GenericStack

open class AEUtil {
	companion object {
		@JvmStatic
		fun fromFluidStack(stack: FluidStack?): GenericStack? {
			if (stack == null || stack.isEmpty()) return null
			val key = AEFluidKey.of(stack)
			return GenericStack(key, stack.getAmount().toLong())
		}

		@JvmStatic
		fun toFluidStack(stack: GenericStack): FluidStack {
			val key = stack.what()
			if (key is AEFluidKey) {
				return toFluidStack(key, stack.amount())
			}
			return FluidStack.EMPTY
		}

		@JvmStatic
		fun toFluidStack(key: AEFluidKey, amount: Long): FluidStack = key.toStack(MathUtils.saturatedCast(amount))

		@JvmStatic
		fun toItemStack(stack: GenericStack): ItemStack {
			val key = stack.what()
			if (key is AEItemKey) {
				return toItemStack(key, stack.amount())
			}
			return ItemStack.EMPTY
		}

		@JvmStatic
		fun toItemStack(key: AEItemKey, amount: Long): ItemStack = key.toStack(MathUtils.saturatedCast(amount))

		@JvmStatic
		fun matches(key: AEFluidKey, stack: FluidStack): Boolean = key.matches(stack)
	}
}
