package com.modularmc.gtpm.common.machine.multiblock.part

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.machine.fancyconfigurator.DistinctPartConfigurator
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart
import com.modularmc.gtpm.api.machine.multiblock.part.TieredIOPartMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank

import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.fluids.crafting.FluidIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient
import net.neoforged.neoforge.transfer.fluid.FluidUtil

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import it.unimi.dsi.fastutil.objects.ObjectArrayList

class CreativeInputHatchPartMachine(info: BlockEntityCreationInfo) :
	TieredIOPartMachine(info, IO.IN),
	IDistinctPart {
	@SyncToClient
	private val creativeTanks: Array<CustomFluidTank> = Array(SLOT_COUNT) { CustomFluidTank(FluidType.BUCKET_VOLUME.toLong()) }

	@JvmField
	@SaveField
	val tank: NotifiableFluidTank = attachTrait(InfinityFluidTank(creativeTanks.asList()))

	@SaveField
	@SyncBoth
	private var distinct = false

	override fun onLoad() {
		super.onLoad()
		handlerList.isDistinct = distinct
		handlerList.color = paintingColor
		syncDataHolder.markClientSyncFieldDirty("creativeTanks")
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

	@RPCMethod
	fun setCreativeHatchFluid(slot: Int, fluid: FluidStack) {
		if (slot !in 0..<SLOT_COUNT) return
		if (fluid.isEmpty) {
			tank.storages[slot].set(FluidStack.EMPTY)
			syncDataHolder.markClientSyncFieldDirty("creativeTanks")
			return
		}
		for (i in 0..<SLOT_COUNT) {
			if (i == slot) continue
			val existing = FluidUtil.getStack(tank, i)
			if (!existing.isEmpty && FluidStack.isSameFluidSameComponents(existing, fluid)) {
				return
			}
		}
		tank.storages[slot].set(fluid.copyWithAmount(FluidType.BUCKET_VOLUME))
		syncDataHolder.markClientSyncFieldDirty("creativeTanks")
	}

	private fun createPhantomSlot(player: Player, slotIndex: Int, x: Int, y: Int): GTPhantomFluidSlotElement {
		val slot = object : GTPhantomFluidSlotElement(
			{ FluidUtil.getStack(creativeTanks[slotIndex], 0) },
			{ updateSlot(player, slotIndex, it) },
			{ FluidType.BUCKET_VOLUME },
		) {
			override fun screenTick() {
				refreshFromSupplier()
				setShowAmount(false)
				super.screenTick()
			}
		}
		slot.setBackgroundTexture(GuiTextures.FLUID_SLOT)
		slot.setShowAmount(false)
		slot.addEventListener(UIEvents.MOUSE_DOWN) { event ->
			if (!player.level().isClientSide) return@addEventListener
			when (event.button) {
				0 -> {
					val carried = player.containerMenu.carried
					if (carried.isEmpty) {
						slot.setFluid(FluidStack.EMPTY)
					} else {
						val fluid = FluidUtil.getFirstStackContained(carried)
						if (!fluid.isEmpty) {
							slot.setFluid(fluid.copyWithAmount(FluidType.BUCKET_VOLUME))
						}
					}
					event.stopImmediatePropagation()
					event.hasHandler = true
				}

				1, 2 -> {
					slot.setFluid(FluidStack.EMPTY)
					event.stopImmediatePropagation()
					event.hasHandler = true
				}
			}
		}
		return UITemplate.setBounds(slot, x, y, 18, 18)
	}

	private fun updateSlot(player: Player, slotIndex: Int, fluid: FluidStack) {
		val normalized = if (fluid.isEmpty) FluidStack.EMPTY else fluid.copyWithAmount(FluidType.BUCKET_VOLUME)
		setCreativeHatchFluid(slotIndex, normalized)
		if (player.level().isClientSide) {
			rpcToServer("setCreativeHatchFluid", slotIndex, normalized)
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
	}

	private class InfinityFluidTank(storages: List<CustomFluidTank>) : NotifiableFluidTank(storages, IO.IN, IO.NONE) {
		private fun matchesAny(ingredient: FluidIngredient): Boolean {
			for (storage in storages) {
				val stack = FluidUtil.getStack(storage, 0)
				if (!stack.isEmpty && ingredient.test(stack)) return true
			}
			return false
		}

		override fun extractBulk(demands: List<Content>, simulate: Boolean): List<Content> {
			if (!handlerIO.support(IO.IN)) return demands
			var left: ObjectArrayList<Content>? = null
			for (entry in demands) {
				val fluid = (entry.content as SizedFluidIngredient).ingredient()
				if (fluid.fluids().isEmpty() || matchesAny(fluid)) continue
				if (left == null) left = ObjectArrayList(demands.size)
				left.add(entry)
			}
			return left ?: emptyList()
		}

		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<SizedFluidIngredient>, simulate: Boolean): MutableList<SizedFluidIngredient> {
			if (!handlerIO.support(io) || io != IO.IN) return left
			val iterator = left.listIterator()
			while (iterator.hasNext()) {
				val ingredient = iterator.next()
				val raw = ingredient.ingredient()
				val fluid = (raw as? IntProviderFluidIngredient)?.inner ?: raw
				if (ingredient.amount() <= 0 || fluid.fluids().isEmpty() || matchesAny(fluid)) {
					iterator.remove()
				}
			}
			return left
		}

		override fun getTotalContentAmount(): Double = if (isEmpty) 0.0 else Int.MAX_VALUE.toDouble()
	}

	companion object {
		private const val GRID_SIZE = 3
		private const val SLOT_COUNT = GRID_SIZE * GRID_SIZE
	}
}
