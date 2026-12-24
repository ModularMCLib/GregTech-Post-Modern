package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.*
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.machine.trait.MachineTraitType
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.delivery.BufferedRecipeOutput
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.integration.ae2.gui.element.place
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.utils.KeyStorage

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualItemHeightMode
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualScrollerView
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO

@TransVariants(
	keyPrefix = "gtpm.gui",
	value = [
		Variant(
			id = "me_network.offline",
			source = "Network Status: §4Offline§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "网络状态：§4离线§r")],
		), Variant(
			id = "me_network.online",
			source = "Network Status: §2Online§r",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "网络状态：§2在线§r")],
		), Variant(
			id = "waiting_list",
			source = "Sending Queue:",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "发送队列：")],
		),
	],
)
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

	private fun createWaitingList(): UIElement {
		val view = object : VirtualScrollerView<KeyStorage.Entry>() {
			private var displayed: List<KeyStorage.Entry> = emptyList()

			override fun screenTick() {
				val current = internalBuffer.entries
				if (current !== displayed) {
					displayed = current
					setItems(current)
				}
				super.screenTick()
			}
		}
		return UITemplate.setBounds(view, 5, 20, 158, 54).apply {
			scrollerStyle {
				it.mode(ScrollerMode.VERTICAL).verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
					.adaptiveWidth(false).adaptiveHeight(false).minScrollPixel(18f).maxScrollPixel(18f)
			}
			virtualScrollerViewStyle { it.itemHeightMode(VirtualItemHeightMode.FIXED).estimatedItemHeight(18f).overscanPixels(18f) }
			viewPort.layout { it.paddingAll(0f) }
			viewPort.style { it.backgroundTexture(IGuiTexture.EMPTY) }
			GTScrollerViewElement.styleCompactVerticalScrollbar(this, Component.translatable("gtpm.gui.me_pattern.scroll"))
			setItemUIProvider(::createWaitingRow)
		}
	}

	private fun createWaitingRow(entry: KeyStorage.Entry): UIElement = UITemplate.setBounds(UIElement(), 0, 0, 158, 18).apply {
		addChild(GTImageElement(18, 0, 140, 18, GuiTextures.NUMBER_BACKGROUND).apply { setAllowHitTest(false) })
		val suffix = if (entry.key is AEFluidKey) " mB" else ""
		val count = String.format("%,d", entry.amount) + suffix
		when (val key = entry.key) {
			is AEItemKey -> place(GTItemSlotElement(), 0, 0, 18, 18) {
				setCanPutItems(false).setCanTakeItems(false).setIngredientIO(IngredientIO.NONE).setBackgroundTexture(GuiTextures.SLOT)
				setItem(key.toStack(1), false)
				setOnAddedTooltips { _, lines -> lines.add(Component.literal(count)) }
			}

			is AEFluidKey -> place(GTFluidSlotElement(), 0, 0, 18, 18) {
				setFluid(key.toStack(1)).setCapacity(1).setShowAmount(false)
					.setAllowClickFilled(false).setAllowClickDrained(false).setIngredientIO(IngredientIO.NONE)
					.setBackgroundTexture(GuiTextures.FLUID_SLOT)
				setOnAddedTooltips { _, lines -> lines.add(Component.literal(count)) }
			}
		}
		addChild(
			GTLabelElement(21, 0, 134, 18, Component.literal("x$count")).apply {
				setTextColor(-1).setTextShadow(true).setTextAlignHorizontal(Horizontal.LEFT).setTextAlignVertical(Vertical.CENTER)
				setAllowHitTest(false)
			},
		)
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
			return source.items.firstOrNull()?.takeUnless { it.isEmpty }?.let { AEItemKey.of(it) }
		}
	}

	private inner class FluidOutput : OutputPort<SizedFluidIngredient, AEFluidKey>() {
		override fun getTraitType(): MachineTraitType<FluidOutput> = FLUID_PORT

		override fun getCapability(): RecipeCapability<SizedFluidIngredient> = FluidRecipeCapability.CAP

		override fun outputKey(resource: SizedFluidIngredient): AEFluidKey? {
			val ingredient = resource.ingredient()
			val source = (ingredient as? IntProviderFluidIngredient)?.inner ?: ingredient
			return source.stacks.firstOrNull()?.takeUnless { it.isEmpty }?.let { AEFluidKey.of(it) }
		}
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement = UITemplate.setBounds(UIElement(), 0, 0, PAGE_WIDTH, PAGE_HEIGHT).apply {
		style { it.backgroundTexture(GuiTextures.BACKGROUND_INVERSE) }
		addChildren(
			object : GTLabelElement(5, 0, 160, 10, networkStatus()) {
				override fun screenTick() {
					setValue(networkStatus())
					super.screenTick()
				}
			}.setId("me_network_status"),
			GTLabelElement(5, 10, 160, 10, Component.translatable("gtpm.gui.waiting_list")).setId("me_output_waiting_list_label"),
			createWaitingList(),
		)
	}

	override fun getPageWidth(): Int = PAGE_WIDTH

	override fun getPageHeight(): Int = PAGE_HEIGHT

	companion object {
		private const val PAGE_WIDTH = 170
		private const val PAGE_HEIGHT = 74
		private val ITEM_PORT = MachineTraitType(ItemOutput::class.java)
		private val FLUID_PORT = MachineTraitType(FluidOutput::class.java)
	}
}
