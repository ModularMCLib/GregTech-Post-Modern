package com.modularmc.gtpm.common.machine.multiblock.part

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator
import com.modularmc.gtpm.api.machine.fancyconfigurator.DistinctPartConfigurator
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.machine.multiblock.part.TieredIOPartMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour
import com.modularmc.gtpm.config.GTPMConfigHolder

import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.transfer.item.ItemUtil

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import it.unimi.dsi.fastutil.objects.ObjectArrayList

class CreativeInputBusPartMachine(info: BlockEntityCreationInfo) :
	TieredIOPartMachine(info, IO.IN),
	IDistinctPart,
	IHasCircuitSlot {
	@SaveField
	val inventory: NotifiableItemStackHandler = attachTrait(InfinityItemStackHandler(SLOT_COUNT))

	@SaveField
	@SyncToClient
	private var circuitSlotEnabled = true

	@SaveField
	private val circuitInventory: NotifiableItemStackHandler = attachTrait(
		NotifiableItemStackHandler(1, IO.IN, IO.NONE)
			.setFilter(IntCircuitBehaviour::isIntegratedCircuit)
			.shouldSearchContent(false)
			.shouldDropInventoryInWorld(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit),
	)

	@SaveField
	@SyncBoth
	private var distinct = false

	override fun getCircuitInventory(): NotifiableItemStackHandler = circuitInventory

	override fun isCircuitSlotEnabled(): Boolean = circuitSlotEnabled

	override fun onLoad() {
		super.onLoad()
		handlerList.isDistinct = distinct
		handlerList.color = paintingColor
	}

	override fun onPaintingColorChanged(color: Int) {
		handlerList.setColor(color, true)
	}

	override fun tintColor(index: Int): Int = if (index == 9) realColor else -1

	override fun isDistinct(): Boolean = distinct

	override fun setDistinct(isDistinct: Boolean) {
		distinct = isDistinct
		handlerList.setDistinctAndNotify(distinct)
	}

	@ServerFieldChangeListener(fieldName = ["distinct"])
	private fun onDistinctChanged(oldDistinct: Boolean, newDistinct: Boolean) {
		handlerList.setDistinctAndNotify(newDistinct)
	}

	override fun addedToController(controller: MultiblockControllerMachine, structureName: String) {
		if (!controller.allowCircuitSlots()) {
			if (!GTPMConfigHolder.INSTANCE.machines.ghostCircuit) {
				circuitInventory.dropInventoryInWorld()
			} else {
				circuitInventory.storage.set(0, ItemStack.EMPTY)
			}
			circuitSlotEnabled = false
		}
		super.addedToController(controller, structureName)
	}

	override fun removedFromController(controller: MultiblockControllerMachine, structureName: String) {
		super.removedFromController(controller, structureName)
		if (controllers.any { !it.allowCircuitSlots() }) return
		circuitSlotEnabled = true
	}

	@RPCMethod
	fun setCreativeBusItem(slot: Int, stack: ItemStack) {
		if (slot !in 0..<SLOT_COUNT) return
		if (stack.isEmpty) {
			inventory.storage.set(slot, ItemStack.EMPTY)
			return
		}
		for (i in 0..<SLOT_COUNT) {
			if (i == slot) continue
			val existing = ItemUtil.getStack(inventory, i)
			if (!existing.isEmpty && ItemStack.isSameItemSameComponents(existing, stack)) {
				return
			}
		}
		inventory.storage.set(slot, stack.copyWithCount(1))
	}

	private fun createPhantomSlot(player: Player, slotIndex: Int, x: Int, y: Int): GTPhantomItemSlotElement {
		val slot = object : GTPhantomItemSlotElement(
			{ ItemUtil.getStack(inventory, slotIndex) },
			{ updateSlot(player, slotIndex, it) },
			{ 1 },
		) {
			override fun screenTick() {
				refreshFromSupplier()
				super.screenTick()
			}
		}
		slot.setBackgroundTexture(GuiTextures.SLOT)
		slot.addEventListener(UIEvents.MOUSE_DOWN) { event ->
			if (!player.level().isClientSide) return@addEventListener
			when (event.button) {
				0 -> {
					val carried = player.containerMenu.carried
					slot.setItem(if (carried.isEmpty) ItemStack.EMPTY else carried.copyWithCount(1))
					event.stopImmediatePropagation()
					event.hasHandler = true
				}

				1, 2 -> {
					slot.setItem(ItemStack.EMPTY)
					event.stopImmediatePropagation()
					event.hasHandler = true
				}
			}
		}
		return UITemplate.setBounds(slot, x, y, 18, 18)
	}

	private fun updateSlot(player: Player, slotIndex: Int, stack: ItemStack) {
		val normalized = if (stack.isEmpty) ItemStack.EMPTY else stack.copyWithCount(1)
		setCreativeBusItem(slotIndex, normalized)
		if (player.level().isClientSide) {
			rpcToServer("setCreativeBusItem", slotIndex, normalized)
		}
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		val player = shell.openingPlayer
		val root = UITemplate.setBounds(UIElement(), 0, 0, pageWidth, pageHeight)
		val container = UITemplate.setBounds(UIElement(), 4, 4, 18 * GRID_SIZE + 8, 18 * GRID_SIZE + 8)
		UITemplate.setBackgroundTexture(container, GuiTextures.BACKGROUND_INVERSE)

		var index = 0
		for (y in 0..<GRID_SIZE) {
			for (x in 0..<GRID_SIZE) {
				container.addChild(createPhantomSlot(player, index++, 4 + x * 18, 4 + y * 18))
			}
		}
		root.addChild(container)
		return root
	}

	override fun getPageWidth(): Int = 18 * GRID_SIZE + 16

	override fun getPageHeight(): Int = 18 * GRID_SIZE + 16

	override fun attachConfigurators(configuratorPanel: ConfiguratorPanel) {
		DistinctPartConfigurator.attachConfigurators(configuratorPanel, this)
		if (circuitSlotEnabled) {
			configuratorPanel.attachConfigurators(CircuitFancyConfigurator(this))
		}
	}

	private class InfinityItemStackHandler(slots: Int) : NotifiableItemStackHandler(slots, IO.IN, IO.NONE) {
		init {
			shouldDropInventoryInWorld(false)
		}

		private fun matchesAny(ingredient: Ingredient): Boolean {
			for (slot in 0..<storage.size()) {
				val stack = ItemUtil.getStack(storage, slot)
				if (!stack.isEmpty && ingredient.test(stack)) return true
			}
			return false
		}

		override fun extractBulk(demands: List<Content>, simulate: Boolean): List<Content> {
			if (!handlerIO.support(IO.IN)) return demands
			var left: ObjectArrayList<Content>? = null
			for (entry in demands) {
				val item = (entry.content as SizedIngredient).ingredient()
				if (item.isEmpty || matchesAny(item)) continue
				if (left == null) left = ObjectArrayList(demands.size)
				left.add(entry)
			}
			return left ?: emptyList()
		}

		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<SizedIngredient>, simulate: Boolean): MutableList<SizedIngredient> {
			if (!handlerIO.support(io) || io != IO.IN) return left
			val iterator = left.listIterator()
			while (iterator.hasNext()) {
				val ingredient = iterator.next()
				val raw = ingredient.ingredient()
				val item = (raw.customIngredient as? IntProviderIngredient)?.inner ?: raw
				if (ingredient.count() <= 0 || item.isEmpty || matchesAny(item)) {
					iterator.remove()
				}
			}
			return left
		}

		override fun getTotalContentAmount(): Double = if (isEmpty) 0.0 else Int.MAX_VALUE.toDouble()
	}

	companion object {
		private const val GRID_SIZE = 5
		private const val SLOT_COUNT = GRID_SIZE * GRID_SIZE
	}
}
