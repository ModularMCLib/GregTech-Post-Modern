package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternSupplyPage
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystItems
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystTanks
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEFluidList
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEItemList
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot

import com.modularmc.mmclutils.utils.MathUtils

import net.minecraft.world.item.ItemStack

import appeng.api.config.Actionable
import appeng.api.crafting.IPatternDetails
import appeng.api.crafting.PatternDetailsHelper
import appeng.api.networking.IGrid
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.GenericStack
import appeng.api.storage.MEStorage
import appeng.crafting.pattern.EncodedPatternItem
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** 每张样板各自补充一组物品和流体输入。此舱室不向 AE 网络发布合成样板。*/
class MEPatternConfigInputPartMachine(info: BlockEntityCreationInfo) : MEInputPartMachine(info, true) {
	@SaveField
	@SyncToClient
	val patterns = CustomItemStackHandler(GROUPS)

	@SaveField
	private val items: Array<ExportOnlyAEItemList>

	@SaveField
	private val fluids: Array<ExportOnlyAEFluidList>

	@SaveField
	val catalysts: Array<NotifiableItemStackHandler>

	@SaveField
	val tanks: Array<NotifiableFluidTank>

	@SaveField
	@SyncToClient
	val batches = IntArray(GROUPS) { 1 }

	@SaveField
	@SyncToClient
	val gates = IntArray(GROUPS)

	@SaveField
	@SyncToClient
	val thresholds = IntArray(GROUPS) { 32 }

	private val ports: ObjectList<RecipeHandlerList> = ObjectArrayList<RecipeHandlerList>(GROUPS)
	private val details = arrayOfNulls<IPatternDetails>(GROUPS)

	@SaveField
	@SyncToClient
	private var crafting = 0
	private var dirty = true
	private val desired: Object2LongLinkedOpenHashMap<AEKey> = Object2LongLinkedOpenHashMap<AEKey>(SLOTS)

	init {
		patterns.setFilter { it.item is EncodedPatternItem<*> }
		patterns.setOnContentsChanged(::patternChanged)
		// 按组挂载各组件，维持存档中的顺序。
		val groups = Array(GROUPS) {
			SupplyGroup(
				attachTrait(ExportOnlyAEItemList(SLOTS)),
				attachTrait(ExportOnlyAEFluidList(this, SLOTS)),
				attachTrait(PatternCatalystItems()),
				attachTrait(PatternCatalystTanks()),
			).also { group ->
				ports.add(
					RecipeHandlerList.of(IO.IN, group.items, group.fluids, group.catalysts, group.tank, circuitInventory)
						.apply { isDistinct = true },
				)
			}
		}
		items = Array(GROUPS) { groups[it].items }
		fluids = Array(GROUPS) { groups[it].fluids }
		catalysts = Array(GROUPS) { groups[it].catalysts }
		tanks = Array(GROUPS) { groups[it].tank }
	}

	private class SupplyGroup(val items: ExportOnlyAEItemList, val fluids: ExportOnlyAEFluidList, val catalysts: NotifiableItemStackHandler, val tank: NotifiableFluidTank)

	public override fun onLoad() {
		super.onLoad()
		dirty = true
	}

	override fun getRecipeHandlers(): ObjectList<RecipeHandlerList> = ports

	fun patternChanged() {
		dirty = true
	}

	fun requestsCrafting(group: Int): Boolean = (crafting and (1 shl group)) != 0

	@RPCMethod
	fun configureSupply(group: Int, pattern: ItemStack, copies: Int, gate: Int, limit: Int, request: Boolean) {
		if (group !in 0..<GROUPS || copies < 1 || gate !in 0..2 || limit < 1) return
		if (!ItemStack.isSameItemSameComponents(pattern, patterns.getStackInSlot(group))) return
		batches[group] = copies
		gates[group] = gate
		thresholds[group] = limit
		crafting = if (request) crafting or (1 shl group) else crafting and (1 shl group).inv()
	}

	override fun updateInputs(grid: IGrid, network: MEStorage) {
		for (i in 0..<GROUPS) {
			if (dirty) details[i] = PatternDetailsHelper.decodePattern(patterns.getStackInSlot(i), level)
			val pattern = details[i]
			val active = pattern != null && when (gates[i]) {
				0 -> true

				1 -> network.extract(
					pattern.primaryOutput.what(),
					thresholds[i].toLong(),
					Actionable.SIMULATE,
					actionSource,
				) < thresholds[i]

				2 -> grid.craftingService.isRequesting(pattern.primaryOutput.what())

				else -> false
			}
			desired.clear()
			if (active && !collectDesired(pattern, batches[i].toLong())) desired.clear()
			var item = 0
			var fluid = 0
			for (entry in desired.object2LongEntrySet()) {
				if (entry.key is AEItemKey) {
					item++
				} else {
					fluid++
				}
			}
			if (item > SLOTS || fluid > SLOTS) desired.clear()
			item = 0
			fluid = 0
			val itemSlots = items[i].getInventory()
			val fluidSlots = fluids[i].getInventory()
			val request = requestsCrafting(i)
			for (entry in desired.object2LongEntrySet()) {
				val slot = if (entry.key is AEItemKey) itemSlots[item++] else fluidSlots[fluid++]
				supply(network, slot, GenericStack(entry.key, entry.longValue))
				if (request) requestMissing(slot, grid)
			}
			for (slot in item..<SLOTS) supply(network, itemSlots[slot], null)
			for (slot in fluid..<SLOTS) supply(network, fluidSlots[slot], null)
		}
		dirty = false
	}

	private fun collectDesired(pattern: IPatternDetails, copies: Long): Boolean {
		for (input in pattern.inputs) {
			val stack = input.possibleInputs.firstOrNull() ?: return false
			val key = stack.what()
			if (key !is AEItemKey && key !is AEFluidKey) return false
			val count = MathUtils.saturatedMultiplyNonNegative(input.multiplier, copies)
			val total = MathUtils.saturatedMultiplyNonNegative(count, stack.amount())
			if (total <= 0 || total > Int.MAX_VALUE - desired.getLong(key)) return false
			desired.addTo(key, total)
		}
		return true
	}

	private fun supply(network: MEStorage, slot: ExportOnlyAESlot, desired: GenericStack?) {
		if (slot.getConfig() != desired) slot.setConfig(desired)
		if (desired == null && slot.getStock() == null) return
		replenish(network, slot)
	}

	override fun onMachineDestroyed() {
		mainNode.grid?.storageService?.inventory?.let { storage ->
			for (i in 0..<GROUPS) {
				for (slot in items[i].getInventory()) supply(storage, slot, null)
				for (slot in fluids[i].getInventory()) supply(storage, slot, null)
			}
		}
		patterns.dropInventoryInWorld(getLevel(), getBlockPos())
		super.onMachineDestroyed()
	}

	@RPCMethod
	fun clickSupplyCatalyst(sender: RPCSender, group: Int, slot: Int, fluid: Boolean, shift: Boolean) {
		if (group !in 0..<GROUPS || slot !in 0..<9) return
		val player = sender.asPlayer() ?: return
		if (fluid) {
			FluidContainerSlotInteraction(tanks[group].storages[slot], true, true).click(player, shift)
			return
		}
		val menu = player.containerMenu
		val held = menu.carried
		val storage = catalysts[group].storage
		menu.carried = if (held.isEmpty) storage.extractItem(slot, 64, false) else storage.insertItem(slot, held, false)
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement = MEPatternSupplyPage(this, shell)

	override fun getPageWidth(): Int = 178

	override fun getPageHeight(): Int = 70

	companion object {
		const val GROUPS: Int = 9
		private const val SLOTS = 18
	}
}
