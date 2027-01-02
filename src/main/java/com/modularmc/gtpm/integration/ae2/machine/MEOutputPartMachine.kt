package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.machine.trait.MachineTraitType
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.delivery.BufferedRecipeOutput
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.integration.ae2.gui.element.MEOutputQueueElement
import com.modularmc.gtpm.integration.ae2.gui.element.MEOutputQueueElement.Companion.INSET
import com.modularmc.gtpm.integration.ae2.gui.element.MEOutputQueueElement.Companion.ROW_WIDTH
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.utils.KeyStorage

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.network.chat.Component
import net.minecraft.world.item.crafting.display.SlotDisplayContext
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient
import net.neoforged.neoforge.fluids.crafting.display.ForFluidStacks

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement

@TransPrefix(valuePrefix = "gtpm.gui")
@VariantEnUS("me_network.offline", "Network Status: §4Offline§r")
@VariantZhCN("me_network.offline", "网络状态：§4离线§r")
@VariantEnUS("me_network.online", "Network Status: §2Online§r")
@VariantZhCN("me_network.online", "网络状态：§2在线§r")
@VariantEnUS("waiting_list", "Sending Queue:")
@VariantZhCN("waiting_list", "发送队列：")
abstract class MEOutputPartMachine protected constructor(info: BlockEntityCreationInfo, items: Boolean, fluids: Boolean) :
	MEPartMachine(info, IO.OUT),
	IGridConnectedMachine {
	@SaveField
	@SyncToClient
	private val internalBuffer = KeyStorage()

	init {
		val itemPort = if (items) attachTrait(ItemOutput()) else null
		val fluidPort = if (fluids) attachTrait(FluidOutput()) else null
		internalBuffer.setOnContentsChanged {
			itemPort?.notifyListeners()
			fluidPort?.notifyListeners()
			updateInventorySubscription()
		}
	}

	protected open fun outputPriority(): Int = 0

	override fun onMachineDestroyed() {
		val network = getMainNode().grid?.storageService?.inventory
		if (network != null && !internalBuffer.isEmpty) internalBuffer.insertInventory(network, actionSource)
		super.onMachineDestroyed()
	}

	override fun shouldSubscribe(): Boolean = super.shouldSubscribe() && !internalBuffer.isEmpty

	override fun autoIO() {
		if (!shouldSyncME() || !updateMEStatus()) return
		getMainNode().grid?.storageService?.inventory?.let { internalBuffer.insertInventory(it, actionSource) }
	}

	private fun networkStatus(): Component = Component.translatable(if (isOnline()) "gtpm.gui.me_network.online" else "gtpm.gui.me_network.offline")

	private abstract inner class OutputPort<T : Any, K : AEKey> :
		NotifiableRecipeHandlerTrait<T>(),
		BufferedRecipeOutput<T, K> {
		override fun getPriority(): Int = outputPriority()

		override fun getHandlerIO(): IO = IO.OUT

		override fun getSize(): Int = 1

		override fun acceptOutput(key: K, amount: Long): Long = internalBuffer.addOutput(key, amount)

		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: List<T>, simulate: Boolean): List<T> = if (io == IO.OUT) route(left, simulate) else left

		override fun getContents(): List<Any> = emptyList()

		override fun getTotalContentAmount(): Double = 0.0
	}

	private inner class ItemOutput : OutputPort<SizedIngredient, AEItemKey>() {
		override fun getTraitType(): MachineTraitType<ItemOutput> = ITEM_PORT

		override fun getCapability(): RecipeCapability<SizedIngredient> = ItemRecipeCapability.CAP

		override fun outputKey(resource: SizedIngredient): AEItemKey? {
			val ingredient = resource.ingredient()
			val source = (ingredient.customIngredient as? IntProviderIngredient)?.inner ?: ingredient
			val context = SlotDisplayContext.fromLevel(this@MEOutputPartMachine.level ?: return null)
			return source.display().resolveForFirstStack(context).takeUnless { it.isEmpty }?.let { AEItemKey.of(it) }
		}
	}

	private inner class FluidOutput : OutputPort<SizedFluidIngredient, AEFluidKey>() {
		override fun getTraitType(): MachineTraitType<FluidOutput> = FLUID_PORT

		override fun getCapability(): RecipeCapability<SizedFluidIngredient> = FluidRecipeCapability.CAP

		override fun outputKey(resource: SizedFluidIngredient): AEFluidKey? {
			val ingredient = resource.ingredient()
			val source = (ingredient as? IntProviderFluidIngredient)?.inner ?: ingredient
			val context = SlotDisplayContext.fromLevel(this@MEOutputPartMachine.level ?: return null)
			val stack = source.display().resolve(context, ForFluidStacks<FluidStack> { it }).findFirst().orElse(null)
			return stack?.takeUnless { it.isEmpty }?.let { AEFluidKey.of(it) }
		}
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement = UITemplate.setBounds(UIElement(), 0, 0, PAGE_WIDTH, getPageHeight()).apply {
		style { it.backgroundTexture(GuiTextures.BACKGROUND_INVERSE) }
		addChildren(
			object : GTLabelElement(INSET, INSET, ROW_WIDTH, 10, networkStatus()) {
				override fun screenTick() {
					setValue(networkStatus())
					super.screenTick()
				}
			}.setId("me_network_status"),
			GTLabelElement(INSET, INSET + 10, ROW_WIDTH, 10, Component.translatable("gtpm.gui.waiting_list")).setId("me_output_waiting_list_label"),
			MEOutputQueueElement(internalBuffer),
		)
	}

	override fun getPageWidth(): Int = PAGE_WIDTH

	override fun getPageHeight(): Int = MEOutputQueueElement.PAGE_HEIGHT

	companion object {
		private const val PAGE_WIDTH = ROW_WIDTH + 2 * INSET
		private val ITEM_PORT = MachineTraitType(ItemOutput::class.java)
		private val FLUID_PORT = MachineTraitType(FluidOutput::class.java)
	}
}
