package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability
import com.modularmc.gtpm.api.machine.trait.MachineTraitType
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.GTRecipeType
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput
import com.modularmc.gtpm.api.recipe.handler.PatternInput
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine.InternalSlot
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferProxyPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine

import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

class InternalSlotRecipeHandler(buffer: MEPatternBufferPartMachine, slots: Array<InternalSlot>) {
	val slotHandlers: ObjectList<RecipeHandlerList>

	init {
		this.slotHandlers = ObjectArrayList<RecipeHandlerList>(slots.size)
		for (i in slots.indices) {
			val slot = slots[i]
			val item: SlotItemRecipeHandler = buffer.attachTrait<SlotItemRecipeHandler>(SlotItemRecipeHandler(slot, i))
			val fluid: SlotFluidRecipeHandler =
				buffer.attachTrait<SlotFluidRecipeHandler>(SlotFluidRecipeHandler(slot, i))
			slot.onContentsChanged = Runnable {
				item.notifyListeners()
				fluid.notifyListeners()
			}
			slotHandlers.add(SlotPort(buffer, buffer, i, item, fluid))
		}
	}

	/** 镜像只提供带颜色的配方入口，资源处理器由实际样板总成持有。*/
	fun forProxy(proxy: MEPatternBufferProxyPartMachine): ObjectList<RecipeHandlerList> {
		val ports = ObjectArrayList<RecipeHandlerList>(slotHandlers.size)
		for (handler in slotHandlers) {
			val slot: SlotPort = handler as SlotPort
			ports.add(SlotPort(proxy, slot.buffer, slot.index, slot.item, slot.fluid))
		}
		return ports
	}

	private class SlotPort(private val entry: MEPatternPartMachine, val buffer: MEPatternBufferPartMachine, val index: Int, val item: SlotItemRecipeHandler, val fluid: SlotFluidRecipeHandler) :
		RecipeHandlerList(IO.IN),
		PatternInput {
		init {
			addHandlers(
				item,
				fluid,
				buffer.slotItems[index],
				buffer.slotFluids[index],
				buffer.slotCircuits[index],
				buffer.getCircuitInventory(),
				buffer.getShareInventory(),
				buffer.getShareTank(),
			)
		}

		override fun getColor(): Int = entry.getPaintingColor()

		override fun entry(): BlockPos = entry.getBlockPos()

		override fun source(): BlockPos = buffer.getBlockPos()

		override fun slot(): Int = index

		override fun revision(): Long = buffer.getPatternRevision(index)

		override fun available(): Boolean = !entry.isRemoved() && !buffer.isRemoved() &&
			(entry === buffer || (entry as MEPatternBufferProxyPartMachine).isLinkedTo(buffer))

		override fun enabled(): Boolean = item.slot.enabled()

		override fun recipeType(): GTRecipeType? = buffer.slotMode(index, entry)

		override fun lockedRecipe(): ResourceLocation? = buffer.routeRecipe(index, entry)

		override fun occupied(): Boolean = !item.slot.isItemEmpty || !fluid.slot.isFluidEmpty

		override fun hasSharedInputs(): Boolean = !buffer.getShareInventory().isEmpty() || !buffer.getShareTank()
			.isEmpty() || !buffer.getCircuitInventory().isEmpty()
	}

	private abstract class SlotRecipeHandler<T>(val slot: InternalSlot, index: Int, private val capability: RecipeCapability<T>) :
		NotifiableRecipeHandlerTrait<T>(),
		BulkRecipeInput {
		private val priority = HIGH + index + 1

		final override fun getPriority(): Int = priority
		final override fun getSize(): Int = 81
		final override fun getCapability(): RecipeCapability<T> = capability
		final override fun getHandlerIO(): IO = IO.IN
		final override fun isDistinct(): Boolean = true
	}

	private class SlotItemRecipeHandler(slot: InternalSlot, index: Int) : SlotRecipeHandler<SizedIngredient>(slot, index, ItemRecipeCapability.CAP) {
		override fun getTraitType(): MachineTraitType<SlotItemRecipeHandler> = TYPE

		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<SizedIngredient>, simulate: Boolean): MutableList<SizedIngredient> {
			if (io != IO.IN || slot.isItemEmpty) return left
			return slot.handleItemInternal(left, simulate)
		}

		override fun extractBulk(demands: MutableList<Content>, simulate: Boolean): MutableList<Content> = slot.extractItems(demands, simulate)

		override fun getContents(): MutableList<Any> = slot.itemContents()

		override fun getTotalContentAmount(): Double = slot.itemAmount().toDouble()

		companion object {
			val TYPE: MachineTraitType<SlotItemRecipeHandler> = MachineTraitType<SlotItemRecipeHandler>(
				SlotItemRecipeHandler::class.java,
			)
		}
	}

	private class SlotFluidRecipeHandler(slot: InternalSlot, index: Int) : SlotRecipeHandler<SizedFluidIngredient>(slot, index, FluidRecipeCapability.CAP) {
		override fun getTraitType(): MachineTraitType<SlotFluidRecipeHandler> = TYPE

		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<SizedFluidIngredient>, simulate: Boolean): MutableList<SizedFluidIngredient> {
			if (io != IO.IN || slot.isFluidEmpty) return left
			return slot.handleFluidInternal(left, simulate)
		}

		override fun extractBulk(demands: MutableList<Content>, simulate: Boolean): MutableList<Content> = slot.extractFluids(demands, simulate)

		override fun getContents(): MutableList<Any> = slot.fluidContents()

		override fun getTotalContentAmount(): Double = slot.fluidAmount().toDouble()

		companion object {
			val TYPE: MachineTraitType<SlotFluidRecipeHandler> = MachineTraitType<SlotFluidRecipeHandler>(
				SlotFluidRecipeHandler::class.java,
			)
		}
	}
}
