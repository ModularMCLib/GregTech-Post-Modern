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
		if (group < 0 || group >= GROUPS || !ItemStack.isSameItemSameComponents(
				pattern,
				patterns.getStackInSlot(group),
			) || copies < 1 || gate < 0 || gate > 2 || limit < 1
		) {
			return
		}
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
					pattern.getPrimaryOutput().what(),
					thresholds[i].toLong(),
					Actionable.SIMULATE,
					actionSource,
				) < thresholds[i]

				2 -> grid.getCraftingService().isRequesting(pattern.getPrimaryOutput().what())

				else -> false
			}
			desired.clear()
			if (active) {
				for (input in pattern.inputs) {
					if (input.getPossibleInputs().size == 0) {
						desired.clear()
						break
					}
					val stack = input.getPossibleInputs()[0]
					var count = MathUtils.saturatedMultiplyNonNegative(input.getMultiplier(), batches[i].toLong())
					count = MathUtils.saturatedMultiplyNonNegative(count, stack.amount())
					if (!(stack.what() is AEItemKey || stack.what() is AEFluidKey) || count <= 0 || count > Int.MAX_VALUE - desired.getLong(
							stack.what(),
						)
					) {
						desired.clear()
						break
					}
					desired.addTo(stack.what(), count)
				}
			}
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
			fluid = 0
			item = fluid
			for (entry in desired.object2LongEntrySet()) {
				val slot =
					if (entry.key is AEItemKey) items[i].getInventory()[item++] else fluids[i].getInventory()[fluid++]
				supply(network, slot, GenericStack(entry.key, entry.getLongValue()))
				if (requestsCrafting(i)) requestMissing(slot, grid)
			}
			while (item < SLOTS) supply(network, items[i].getInventory()[item++], null)
			while (fluid < SLOTS) supply(network, fluids[i].getInventory()[fluid++], null)
		}
		dirty = false
	}

	private fun supply(network: MEStorage, slot: ExportOnlyAESlot, desired: GenericStack?) {
		if (slot.getConfig() != desired) slot.setConfig(desired)
		if (desired == null && slot.getStock() == null) return
		replenish(network, slot)
	}

	override fun onMachineDestroyed() {
		val grid = mainNode.getGrid()
		if (grid != null) {
			val storage = grid.getStorageService().getInventory()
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
		if (group < 0 || group >= GROUPS || slot < 0 || slot >= 9) return
		if (fluid) {
			FluidContainerSlotInteraction(tanks[group].getStorages()[slot], true, true).click(
				sender.asPlayer(),
				shift,
			)
			return
		}
		val menu = sender.asPlayer()?.containerMenu ?: return
		val held = menu.getCarried()
		val storage = catalysts[group].storage
		menu.setCarried(
			if (held.isEmpty()) {
				storage.extractItem(slot, 64, false)
			} else {
				storage.insertItem(
					slot,
					held,
					false,
				)
			},
		)
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement = MEPatternSupplyPage(this, shell)

	override fun getPageWidth(): Int = 178

	override fun getPageHeight(): Int = 70

	companion object {
		const val GROUPS: Int = 9
		private const val SLOTS = 18
	}
}
