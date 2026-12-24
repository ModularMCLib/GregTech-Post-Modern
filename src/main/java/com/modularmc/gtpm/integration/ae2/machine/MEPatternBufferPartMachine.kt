package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction
import com.modularmc.gtpm.api.machine.fancyconfigurator.ButtonConfigurator
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator
import com.modularmc.gtpm.api.machine.fancyconfigurator.FancyInvConfigurator
import com.modularmc.gtpm.api.machine.fancyconfigurator.FancyTankConfigurator
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.recipe.GTRecipeType
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec.Context
import com.modularmc.gtpm.api.sync_system.FieldCodecs.registerContextual
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.data.machines.GTAEMachines
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour
import com.modularmc.gtpm.config.GTPMConfigHolder
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.machine.trait.InternalSlotRecipeHandler
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystItems
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystTanks

import com.modularmc.mmclutils.api.inventory.FluidStackStrategy
import com.modularmc.mmclutils.api.inventory.ItemStackStrategy
import com.modularmc.mmclutils.utils.MathUtils
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.fluids.FluidUtil
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient

import appeng.api.crafting.IPatternDetails
import appeng.api.crafting.IPatternDetails.PatternInputSink
import appeng.api.crafting.PatternDetailsHelper
import appeng.api.implementations.blockentities.PatternContainerGroup
import appeng.api.inventories.InternalInventory
import appeng.api.networking.IGrid
import appeng.api.networking.crafting.ICraftingProvider
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.KeyCounter
import appeng.api.storage.StorageHelper
import appeng.crafting.pattern.EncodedPatternItem
import appeng.helpers.patternprovider.PatternContainer
import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import it.unimi.dsi.fastutil.objects.*
import org.jetbrains.annotations.UnmodifiableView
import org.jetbrains.annotations.VisibleForTesting

import java.util.Arrays
import java.util.function.Predicate
import kotlin.math.min

@TransVariants(
	keyPrefix = "gui.gtpm",
	value = [
		Variant(
			id = "refund_all.desc",
			source = "Return Stored Contents to AE2",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "将共享库存返还到AE2")],
		), Variant(
			id = "share_inventory.desc.0",
			source = "Shares inserted items with all patterns within buffer!",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "与总成内的所有样板共享物品！")],
		), Variant(
			id = "share_inventory.desc.1",
			source = "Allows powerful automation by storing catalysts",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保存不消耗的催化剂，实现更高效的自动化")],
		), Variant(
			id = "share_inventory.title",
			source = "Shared Item Inventory",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "共享物品库存")],
		), Variant(
			id = "share_tank.desc.0",
			source = "Shares inserted fluids/gasses/etc. with all patterns within buffer!",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "与总成内的所有样板共享流体！")],
		), Variant(
			id = "share_tank.title",
			source = "Shared Tank Inventory",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "共享流体库存")],
		),
	],
)
open class MEPatternBufferPartMachine(info: BlockEntityCreationInfo, capacity: Int, private val catalyst: Boolean) :
	MEPatternPartMachine(info),
	IGridConnectedMachine,
	IHasCircuitSlot,
	ICraftingProvider,
	PatternContainer,
	IDataStickInteractable {
	@SaveField
	val slotItems: Array<NotifiableItemStackHandler>

	@SaveField
	val slotFluids: Array<NotifiableFluidTank>

	@SaveField
	val slotCircuits: Array<NotifiableItemStackHandler>

	private val internalPatternInventory: InternalInventory = object : InternalInventory {
		override fun size(): Int = patternInventory.getSlots()

		override fun getStackInSlot(slotIndex: Int): ItemStack = patternInventory.getStackInSlot(slotIndex)

		override fun setItemDirect(slotIndex: Int, stack: ItemStack) {
			patternInventory.setStackInSlot(slotIndex, stack)
			onPatternChange(slotIndex)
		}
	}

	@SaveField
	@SyncToClient
	val patternInventory: CustomItemStackHandler

	@JvmField
	@SaveField
	protected val shareInventory: NotifiableItemStackHandler

	@JvmField
	@SaveField
	protected val shareTank: NotifiableFluidTank

	@JvmField
	@SaveField
	protected val internalInventory: Array<InternalSlot>

	@SaveField
	@SyncToClient
	private var patternRevisions: LongArray

	private val detailsSlotMap: Object2ObjectLinkedOpenHashMap<IPatternDetails, InternalSlot>

	@SyncToClient
	@SaveField
	var customName = ""
		private set

	private var needPatternSync = false

	@SaveField
	private val proxies: ObjectSet<BlockPos> = ObjectOpenHashSet<BlockPos>()
	private val proxyMachines: ReferenceSet<MEPatternBufferProxyPartMachine> =
		ReferenceOpenHashSet<MEPatternBufferProxyPartMachine>()

	@JvmField
	protected val internalRecipeHandler: InternalSlotRecipeHandler

	@SaveField
	private val circuitInventory: NotifiableItemStackHandler

	constructor(info: BlockEntityCreationInfo) : this(info, STANDARD_PATTERN_COUNT, false)

	init {
		patternInventory = CustomItemStackHandler(capacity)
		detailsSlotMap = Object2ObjectLinkedOpenHashMap(capacity)
		circuitInventory = createCircuitSlot(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit)
		patternInventory.setFilter { it.item is EncodedPatternItem<*> }
		val initialRevision = GTValues.RNG.nextLong()
		patternRevisions = LongArray(capacity) { initialRevision }
		// 存档依赖组件的挂载顺序，因此逐槽依次挂载物品、流体和电路组件。
		val slots = Array(capacity) {
			SlotTraits(InternalSlot(this), attachTrait(PatternCatalystItems()), attachTrait(PatternCatalystTanks()), createCircuitSlot(false))
		}
		internalInventory = Array(capacity) { slots[it].inventory }
		slotItems = Array(capacity) { slots[it].items }
		slotFluids = Array(capacity) { slots[it].fluids }
		slotCircuits = Array(capacity) { slots[it].circuit }
		mainNode.addService(ICraftingProvider::class.java, this)
		shareInventory = attachTrait(if (catalyst) PatternCatalystItems() else NotifiableItemStackHandler(9, IO.IN, IO.NONE))
		shareTank = attachTrait(NotifiableFluidTank(9, 8 * FluidType.BUCKET_VOLUME, IO.IN, IO.NONE))
		internalRecipeHandler = InternalSlotRecipeHandler(this, internalInventory)
	}

	private class SlotTraits(val inventory: InternalSlot, val items: NotifiableItemStackHandler, val fluids: NotifiableFluidTank, val circuit: NotifiableItemStackHandler)

	fun isCatalyst(): Boolean = catalyst
	override fun getCircuitInventory(): NotifiableItemStackHandler = circuitInventory
	fun getShareInventory(): NotifiableItemStackHandler = shareInventory
	fun getShareTank(): NotifiableFluidTank = shareTank
	fun getInternalInventory(): Array<InternalSlot> = internalInventory
	fun getInternalRecipeHandler(): InternalSlotRecipeHandler = internalRecipeHandler
	internal fun requestPatternRefresh() = queuePatternSync()

	public override fun onLoad() {
		super.onLoad()
		if (!isRemote()) {
			if (patternRevisions.size != internalInventory.size) {
				patternRevisions = LongArray(internalInventory.size)
				Arrays.fill(patternRevisions, GTValues.RNG.nextLong())
			}
			detailsSlotMap.clear()
			for (i in 0..<patternInventory.getSlots()) {
				val pattern = patternInventory.getStackInSlot(i)
				internalInventory[i].paused = isSlotPaused(i)
				val patternDetails = PatternDetailsHelper.decodePattern(pattern, getLevel())
				internalInventory[i].details = patternDetails
				if (patternDetails != null) detailsSlotMap.putIfAbsent(patternDetails, internalInventory[i])
			}
			queuePatternSync()
		}
	}

	public override fun onUnload() {
		for (proxy in ReferenceArrayList(proxyMachines)) proxy.bufferUnloaded(this)
		super.onUnload()
	}

	fun getPatternRevision(index: Int): Long = patternRevisions[index]

	override fun getRecipeHandlers(): ObjectList<RecipeHandlerList> = internalRecipeHandler.slotHandlers

	override fun isWorkingEnabled(): Boolean = true

	open fun setCustomName(newName: String) {
		if (customName == newName) {
			return
		}
		customName = newName
		queuePatternSync()
	}

	override fun setWorkingEnabled(ignored: Boolean) {}

	override fun shouldSubscribe(): Boolean = super.shouldSubscribe() && needPatternSync

	protected open fun queuePatternSync() {
		needPatternSync = true
		updateInventorySubscription()
	}

	override fun autoIO() {
		if (needPatternSync && isOnline()) {
			needPatternSync = false
			ICraftingProvider.requestUpdate(mainNode)
		}
		updateInventorySubscription()
	}

	fun addProxy(proxy: MEPatternBufferProxyPartMachine) {
		proxies.add(proxy.getBlockPos())
		proxyMachines.add(proxy)
	}

	fun removeProxy(proxy: MEPatternBufferProxyPartMachine) {
		proxies.remove(proxy.getBlockPos())
		proxyMachines.remove(proxy)
	}

	fun getProxies(): @UnmodifiableView ReferenceSet<MEPatternBufferProxyPartMachine> {
		val level = getLevel()
		if (level == null) {
			return ReferenceSets.unmodifiable<MEPatternBufferProxyPartMachine>(proxyMachines)
		}
		val resolvedProxies = ReferenceOpenHashSet<MEPatternBufferProxyPartMachine>()
		val stalePositions = ObjectOpenHashSet<BlockPos>()
		for (pos in ObjectArrayList(proxies)) {
			if (!level.hasChunkAt(pos)) continue
			val machine = getMachine(level, pos)
			if (machine is MEPatternBufferProxyPartMachine) {
				if (machine.buffer === this) {
					resolvedProxies.add(machine)
				} else {
					stalePositions.add(pos)
				}
			} else if (machine != null) {
				stalePositions.add(pos)
			}
		}
		proxies.removeAll(stalePositions)
		proxyMachines.clear()
		proxyMachines.addAll(resolvedProxies)
		return ReferenceSets.unmodifiable<MEPatternBufferProxyPartMachine>(proxyMachines)
	}

	private fun refundAllContents() {
		for (internalSlot in internalInventory) {
			internalSlot.refund()
		}
	}

	@VisibleForTesting
	fun onPatternChange(index: Int) {
		if (isRemote()) return

		refreshPattern(index, true)
	}

	// AE 将自定义数据计入样板身份。编辑选项时保留槽内已有的配方输入。
	private fun refreshPattern(index: Int, replaced: Boolean) {
		val internalInv = internalInventory[index]
		val newPattern = patternInventory.getStackInSlot(index)
		internalInv.paused = isSlotPaused(index)
		val newPatternDetails = PatternDetailsHelper.decodePattern(newPattern, getLevel())
		val oldPatternDetails = internalInv.details
		internalInv.details = newPatternDetails
		if (oldPatternDetails != null && detailsSlotMap.remove(oldPatternDetails, internalInv)) {
			for (other in internalInventory) {
				if (other !== internalInv && oldPatternDetails == other.details) {
					detailsSlotMap.put(oldPatternDetails, other)
					break
				}
			}
		}
		if (newPatternDetails != null) detailsSlotMap.putIfAbsent(newPatternDetails, internalInv)
		if (replaced && oldPatternDetails != newPatternDetails) {
			patternRevisions[index]++
			if (oldPatternDetails != null) internalInv.refund()
			internalInv.onContentsChanged()
		}

		queuePatternSync()
	}

	// 界面操作
	@RPCMethod
	fun setMEPatternBufferName(name: String) {
		setCustomName(name)
	}

	@RPCMethod
	fun refundMEPatternBufferContents() {
		refundAllContents()
	}

	fun getMEPatternBufferShareTankCount(): Int = shareTank.storages.size

	@RPCMethod
	fun clickMEPatternBufferShareTank(sender: RPCSender, tankIndex: Int, shiftDown: Boolean) {
		if (tankIndex < 0 || tankIndex >= getMEPatternBufferShareTankCount()) return
		val player = sender.asPlayer()
		FluidContainerSlotInteraction(shareTank.getStorages()[tankIndex], true, true)
			.click(player, shiftDown)
	}

	override fun getAvailablePatterns(): ObjectList<IPatternDetails> {
		val available = ObjectArrayList<IPatternDetails>(detailsSlotMap.size)
		detailsSlotMap.forEach { details, slot -> if (!slot.paused) available.add(details) }
		return available
	}

	override fun pushPattern(patternDetails: IPatternDetails, inputHolder: Array<KeyCounter>): Boolean {
		if (!isFormed() || !mainNode.isActive() || !detailsSlotMap.containsKey(patternDetails) || !checkInput(
				inputHolder,
			)
		) {
			return false
		}

		val slot = detailsSlotMap[patternDetails] ?: return false
		if (slot.paused) return false
		slot.pushPattern(patternDetails, inputHolder)
		return true
	}

	override fun isBusy(): Boolean = false

	protected fun checkInput(inputHolder: Array<KeyCounter>): Boolean {
		for (input in inputHolder) {
			for (key in input.keySet()) {
				if (!(key is AEItemKey || key is AEFluidKey)) return false
			}
		}
		return true
	}

	override fun getGrid(): IGrid? = mainNode.getGrid()

	override fun getTerminalPatternInventory(): InternalInventory = internalPatternInventory

	override fun getTerminalGroup(): PatternContainerGroup {
		if (isFormed()) {
			val controller = getControllers().first()
			val controllerDefinition = controller.getDefinition()
			if (!customName.isEmpty()) {
				return PatternContainerGroup(
					AEItemKey.of(controllerDefinition.asStack()),
					Component.literal(customName),
					ObjectList.of(),
				)
			} else {
				val circuitStack = circuitInventory.storage.getStackInSlot(0)
				val circuitConfiguration =
					if (circuitStack.isEmpty()) -1 else IntCircuitBehaviour.getCircuitConfiguration(circuitStack)

				val groupName: Component =
					if (circuitConfiguration != -1) {
						Component.translatable(controllerDefinition.getDescriptionId())
							.append(" - " + circuitConfiguration)
					} else {
						Component.translatable(controllerDefinition.getDescriptionId())
					}

				return PatternContainerGroup(
					AEItemKey.of(controllerDefinition.asStack()),
					groupName,
					ObjectList.of(),
				)
			}
		} else {
			if (!customName.isEmpty()) {
				return PatternContainerGroup(
					AEItemKey.of(GTAEMachines.ME_PATTERN_BUFFER.getItem()),
					Component.literal(customName),
					ObjectList.of(),
				)
			} else {
				return PatternContainerGroup(
					AEItemKey.of(GTAEMachines.ME_PATTERN_BUFFER.getItem()),
					GTAEMachines.ME_PATTERN_BUFFER.get().getDefinition().getItem().getDescription(),
					ObjectList.of(),
				)
			}
		}
	}

	override fun onMachineDestroyed() {
		super.onMachineDestroyed()
		patternInventory.dropInventoryInWorld(getLevel(), getBlockPos())
	}

	override fun onDataStickShiftUse(player: Player, dataStick: ItemStack): InteractionResult {
		dataStick.set<BlockPos>(GTDataComponents.DATA_COPY_POS, getBlockPos())
		return InteractionResult.SUCCESS
	}

	@JvmRecord
	data class BufferData(val items: Object2LongMap<ItemStack>, val fluids: Object2LongMap<FluidStack>)

	fun mergeInternalSlots(): BufferData {
		val items = Object2LongOpenCustomHashMap<ItemStack>(ItemStackStrategy.comparingAllButCount())
		val fluids = Object2LongOpenHashMap<FluidStack>()
		for (slot in internalInventory) {
			slot.itemInventoryForSerialization.object2LongEntrySet().fastForEach { items.addTo(it.key, it.longValue) }
			slot.fluidInventoryForSerialization.object2LongEntrySet().fastForEach { fluids.addTo(it.key, it.longValue) }
		}
		return BufferData(items, fluids)
	}

	open class InternalSlot(private val owner: MEPatternBufferPartMachine) {
		var onContentsChanged = Runnable {}
		internal var paused = false
		internal var details: IPatternDetails? = null

		fun enabled(): Boolean = !paused

		val itemInventoryForSerialization: Object2LongOpenCustomHashMap<ItemStack> =
			Object2LongOpenCustomHashMap<ItemStack>(
				ItemStackStrategy.comparingAllButCount(),
			)
		val fluidInventoryForSerialization: Object2LongOpenCustomHashMap<FluidStack> =
			Object2LongOpenCustomHashMap<FluidStack>(
				FluidStackStrategy.comparingAllButAmount(),
			)
		private var itemStacks: ObjectList<Any>? = null
		private var fluidStacks: ObjectList<Any>? = null

		val isItemEmpty: Boolean
			get() = itemInventoryForSerialization.isEmpty()

		val isFluidEmpty: Boolean
			get() = fluidInventoryForSerialization.isEmpty()

		fun onContentsChanged() {
			itemStacks = null
			fluidStacks = null
			onContentsChanged.run()
		}

		private fun add(what: AEKey, amount: Long) {
			if (amount <= 0L) return
			if (what is AEItemKey) {
				val stack = what.toStack()
				itemInventoryForSerialization.addTo(stack, amount)
			} else if (what is AEFluidKey) {
				val stack = what.toStack(1)
				fluidInventoryForSerialization.addTo(stack, amount)
			}
		}

		// 配方索引只需要每个键的代表堆叠，扣料时读取映射中的准确数量。
		fun itemContents(): ObjectList<Any> {
			if (itemStacks == null) {
				itemStacks = ObjectArrayList<Any>(itemInventoryForSerialization.size).apply {
					itemInventoryForSerialization.object2LongEntrySet().fastForEach {
						add(it.key.copyWithCount(MathUtils.saturatedCast(it.longValue)))
					}
				}
			}
			return itemStacks!!
		}

		fun fluidContents(): ObjectList<Any> {
			if (fluidStacks == null) {
				fluidStacks = ObjectArrayList<Any>(fluidInventoryForSerialization.size).apply {
					fluidInventoryForSerialization.object2LongEntrySet().fastForEach {
						add(it.key.copyWithAmount(MathUtils.saturatedCast(it.longValue)))
					}
				}
			}
			return fluidStacks!!
		}

		fun itemAmount(): Long = total(this.itemInventoryForSerialization)

		fun fluidAmount(): Long = total(this.fluidInventoryForSerialization)

		fun refund() {
			val network = owner.mainNode.grid
			if (network != null) {
				val networkInv = network.getStorageService().getInventory()
				val energy = network.getEnergyService()

				run {
					val it = itemInventoryForSerialization.object2LongEntrySet().iterator()
					while (it.hasNext()) {
						val entry: Object2LongMap.Entry<ItemStack> = it.next()!!
						val stack = entry.key
						var count = entry.getLongValue()
						if (stack.isEmpty() || count == 0L) {
							it.remove()
							continue
						}

						val key = AEItemKey.of(stack)
						if (key == null) {
							continue
						}

						val inserted = StorageHelper.poweredInsert(energy, networkInv, key, count, owner.actionSource)
						if (inserted > 0) {
							count -= inserted
							if (count == 0L) {
								it.remove()
							} else {
								entry.setValue(count)
							}
						}
					}
				}

				val it = fluidInventoryForSerialization.object2LongEntrySet().iterator()
				while (it.hasNext()) {
					val entry: Object2LongMap.Entry<FluidStack> = it.next()!!
					val stack = entry.key
					var amount = entry.getLongValue()
					if (stack.isEmpty() || amount == 0L) {
						it.remove()
						continue
					}

					val key = AEFluidKey.of(stack)
					if (key == null) {
						continue
					}

					val inserted = StorageHelper.poweredInsert(energy, networkInv, key, amount, owner.actionSource)
					if (inserted > 0) {
						amount -= inserted
						if (amount == 0L) {
							it.remove()
						} else {
							entry.setValue(amount)
						}
					}
				}
				onContentsChanged()
			}
		}

		fun pushPattern(patternDetails: IPatternDetails, inputHolder: Array<KeyCounter>) {
			patternDetails.pushInputsToExternalInventory(
				inputHolder,
				PatternInputSink(::add),
			)
			onContentsChanged()
		}

		fun handleItemInternal(left: MutableList<SizedIngredient>, simulate: Boolean): MutableList<SizedIngredient> {
			val preview = simulate && left.size > 1
			val inventory = if (preview) itemInventoryForSerialization.clone() else this.itemInventoryForSerialization
			var changed = false
			val it = left.listIterator()
			while (it.hasNext()) {
				val ingredient = it.next()
				var item = ingredient.ingredient()
				var amount = ingredient.count()
				val provider = item.customIngredient
				if (provider is IntProviderIngredient) {
					item = provider.inner
					amount = if (simulate) provider.countProvider.maxValue else provider.countProvider.sample(GTValues.RNG)
				}
				if (amount <= 0 || item.hasNoItems()) {
					it.remove()
					continue
				}
				val remaining = extract<ItemStack>(inventory, item, amount.toLong(), !simulate || preview).toInt()
				changed = changed or (remaining < amount)
				if (remaining == 0) {
					it.remove()
				} else if (remaining < amount || item !== ingredient.ingredient()) {
					it.set(
						SizedIngredient(
							item,
							remaining,
						),
					)
				}
			}
			if (!simulate && changed) onContentsChanged()
			return left
		}

		fun handleFluidInternal(left: MutableList<SizedFluidIngredient>, simulate: Boolean): MutableList<SizedFluidIngredient> {
			val preview = simulate && left.size > 1
			val inventory = if (preview) fluidInventoryForSerialization.clone() else this.fluidInventoryForSerialization
			var changed = false
			val it = left.listIterator()
			while (it.hasNext()) {
				val ingredient = it.next()
				var fluid = ingredient.ingredient()
				var amount = ingredient.amount()
				val provider = fluid
				if (provider is IntProviderFluidIngredient) {
					fluid = provider.inner
					amount = if (simulate) provider.countProvider.maxValue else provider.countProvider.sample(GTValues.RNG)
				}
				if (amount <= 0 || fluid.hasNoFluids()) {
					it.remove()
					continue
				}
				val remaining = extract<FluidStack>(inventory, fluid, amount.toLong(), !simulate || preview).toInt()
				changed = changed or (remaining < amount)
				if (remaining == 0) {
					it.remove()
				} else if (remaining < amount || fluid !== ingredient.ingredient()) {
					it.set(
						SizedFluidIngredient(
							fluid,
							remaining,
						),
					)
				}
			}
			if (!simulate && changed) onContentsChanged()
			return left
		}

		fun extractItems(demands: MutableList<Content>, simulate: Boolean): MutableList<Content> = extractBulk(itemInventoryForSerialization, demands, simulate) { (it.content as SizedIngredient).ingredient() }

		fun extractFluids(demands: MutableList<Content>, simulate: Boolean): MutableList<Content> = extractBulk(fluidInventoryForSerialization, demands, simulate) { (it.content as SizedFluidIngredient).ingredient() }

		private inline fun <K : Any> extractBulk(stock: Object2LongOpenCustomHashMap<K>, demands: MutableList<Content>, simulate: Boolean, matcher: (Content) -> Predicate<K>): MutableList<Content> {
			if (stock.isEmpty()) return demands
			val preview = simulate && demands.size > 1
			val inventory = if (preview) stock.clone() else stock
			var left: ObjectArrayList<Content>? = null
			var changed = false
			for (demand in demands) {
				val amount = demand.amount()
				val remaining = extract(inventory, matcher(demand), amount, !simulate || preview)
				changed = changed or (remaining < amount)
				if (remaining == 0L) continue
				if (left == null) left = ObjectArrayList<Content>(demands.size)
				left.add(if (remaining == amount) demand else demand.withAmount(remaining))
			}
			if (!simulate && changed) onContentsChanged()
			return left ?: ObjectList.of()
		}

		companion object {
			private val itemAmounts = amountCodec(ItemStack.OPTIONAL_CODEC).listOf().fieldOf("items")
			private val fluidAmounts = amountCodec(FluidStack.OPTIONAL_CODEC).listOf().fieldOf("fluids")

			init {
				registerContextual(
					InternalSlot::class.java,
					object : ContextualFieldCodec<InternalSlot> {
						override fun codec(context: Context<InternalSlot>): Codec<InternalSlot> = InternalSlot.codec(context)
					},
				)
			}

			/** 两个库存都解码完成后再更新实际槽位，并统一清除一次缓存。 */
			@JvmStatic
			fun codec(context: Context<InternalSlot>): Codec<InternalSlot> = RecordCodecBuilder.create { instance ->
				instance.group(
					itemAmounts.forGetter<InternalSlot> { encodeAmounts(it.itemInventoryForSerialization) },
					fluidAmounts.forGetter<InternalSlot> { encodeAmounts(it.fluidInventoryForSerialization) },
				).apply(instance) { items, fluids ->
					val slot = requireNotNull(context.currentValue) { "Pattern buffer internal slot must be initialized" }
					replaceAmounts(slot.itemInventoryForSerialization, items)
					replaceAmounts(slot.fluidInventoryForSerialization, fluids)
					slot.onContentsChanged()
					slot
				}
			}

			private fun <T : Any> amountCodec(stackCodec: Codec<T>): Codec<Pair<T, Long>> = RecordCodecBuilder.create { instance ->
				instance.group(
					stackCodec.fieldOf("stack").forGetter(Pair<T, Long>::getFirst),
					Codec.LONG.fieldOf("amount").forGetter(Pair<T, Long>::getSecond),
				).apply(instance) { stack, amount -> Pair.of(stack, amount) }
			}

			private fun <T : Any> encodeAmounts(inventory: Object2LongOpenCustomHashMap<T>): List<Pair<T, Long>> = ObjectArrayList<Pair<T, Long>>(inventory.size).apply {
				inventory.object2LongEntrySet().fastForEach { add(Pair.of(it.key, it.longValue)) }
			}

			private fun <T : Any> replaceAmounts(inventory: Object2LongOpenCustomHashMap<T>, amounts: List<Pair<T, Long>>) {
				inventory.clear()
				for (entry in amounts) inventory.put(entry.first, entry.second.toLong())
			}

			private fun total(inventory: Object2LongOpenCustomHashMap<*>): Long {
				var total: Long = 0
				val it = inventory.values.iterator()
				while (it.hasNext()) {
					total = MathUtils.saturatedAddNonNegative(total, it.nextLong())
				}
				return total
			}

			// 键使用单单位堆叠。实际数量和多条目模拟扣除后的数量都存放在映射中。
			private fun <K : Any> extract(inventory: Object2LongOpenCustomHashMap<K>, matches: Predicate<K>, remaining: Long, update: Boolean): Long {
				var remaining = remaining
				val it = inventory.object2LongEntrySet().fastIterator()
				while (it.hasNext()) {
					val entry = it.next()
					val count = entry.getLongValue()
					if (count <= 0 || !matches.test(entry.key)) {
						continue
					}
					val taken = min(count, remaining)
					if (update) {
						if (taken == count) {
							it.remove()
						} else {
							entry.setValue(count - taken)
						}
					}
					remaining -= taken
					if (remaining == 0L) break
				}
				return remaining
			}
		}
	}

	final override val buffer: MEPatternBufferPartMachine get() = this

	private fun settings(index: Int): CompoundTag = patternInventory.getStackInSlot(index)
		.getOrDefault<CustomData>(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
		.copyTag()

	private fun matchesSlotRevision(index: Int, revision: Long): Boolean = index >= 0 && index < internalInventory.size && patternRevisions[index] == revision

	fun hasEncodedPattern(index: Int): Boolean = patternInventory.getStackInSlot(index).getItem() is EncodedPatternItem<*>

	fun isSlotPaused(index: Int): Boolean = !patternInventory.getStackInSlot(index).isEmpty() && settings(index).getBoolean("gtpm:paused")

	fun recipeId(index: Int): String = settings(index).getString("gtpm:recipe")

	protected fun lookupType(id: ResourceLocation): GTRecipeType? {
		val holder = level?.recipeManager?.byKey(id)?.orElse(null)
		return holder?.value()?.type as? GTRecipeType
	}

	open fun routeRecipe(index: Int, entry: MEPatternPartMachine): ResourceLocation? = lockedRecipe(index, entry)

	fun lockedRecipe(index: Int, entry: MEPatternPartMachine): ResourceLocation? {
		val tag = settings(index)
		if (tag.getBoolean("gtpm:unlocked")) return null
		val value = tag.getString("gtpm:recipe")
		if (value.isEmpty()) return null
		val id = ResourceLocation.tryParse(value)
		val mode = entry.selectedMode()
		if (id == null || (mode != null && lookupType(id) !== mode)) return null
		return id
	}

	open fun slotMode(index: Int, entry: MEPatternPartMachine): GTRecipeType? {
		val selected = entry.selectedMode()
		if (selected != null) return selected
		val locked = lockedRecipe(index, entry)
		return if (locked == null) null else lookupType(locked)
	}

	@RPCMethod
	fun configurePatternRecipe(index: Int, revision: Long, value: String, lock: Boolean) {
		var value = value
		if (!matchesSlotRevision(index, revision) || !hasEncodedPattern(index) || value.length > 256) return
		if (!value.isEmpty()) {
			val id = ResourceLocation.tryParse(value)
			if (id == null || (lock && lookupType(id) == null) || (!lock && value != recipeId(index))) return
			value = id.toString()
		}
		val tag = settings(index)
		if (value.isEmpty()) {
			tag.remove("gtpm:recipe")
		} else {
			tag.putString("gtpm:recipe", value)
		}
		if (lock || value.isEmpty()) {
			tag.remove("gtpm:unlocked")
		} else {
			tag.putBoolean("gtpm:unlocked", true)
		}
		updatePattern(index, tag)
	}

	@RPCMethod
	fun setPatternPaused(index: Int, revision: Long, paused: Boolean) {
		if (!matchesSlotRevision(index, revision) || !hasEncodedPattern(index)) return
		val tag = settings(index)
		if (paused) {
			tag.putBoolean("gtpm:paused", true)
		} else {
			tag.remove("gtpm:paused")
		}
		updatePattern(index, tag)
	}

	private fun updatePattern(index: Int, tag: CompoundTag) {
		val stack = patternInventory.getStackInSlot(index).copy()
		if (tag.isEmpty()) {
			stack.remove<CustomData>(DataComponents.CUSTOM_DATA)
		} else {
			stack.set<CustomData>(DataComponents.CUSTOM_DATA, CustomData.of(tag))
		}
		patternInventory.setStackInSlot(index, stack)
		refreshPattern(index, false)
		internalInventory[index].onContentsChanged()
		invalidateMatches()
		for (proxy in proxyMachines) proxy.invalidateMatches()
	}

	@RPCMethod
	fun clickPatternItem(sender: RPCSender, index: Int, revision: Long, slot: Int) {
		if (!matchesSlotRevision(index, revision) || slot < 0 || slot >= 9) return
		val menu = sender.asPlayer()?.containerMenu ?: return
		val carried = menu.getCarried()
		val storage = slotItems[index].storage
		if (carried.isEmpty()) {
			menu.setCarried(storage.extractItem(slot, 64, false))
		} else {
			menu.setCarried(storage.insertItem(slot, carried, false))
		}
	}

	@RPCMethod
	fun clickPatternFluid(sender: RPCSender, index: Int, revision: Long, slot: Int, shiftDown: Boolean) {
		if (!matchesSlotRevision(index, revision) || slot < 0 || slot >= 9) return
		FluidContainerSlotInteraction(slotFluids[index].getStorages()[slot], true, true)
			.click(sender.asPlayer(), shiftDown)
	}

	@RPCMethod
	fun configurePatternCircuit(index: Int, revision: Long, value: Int) {
		if (!matchesSlotRevision(index, revision) || value < -1 || value > 32 || !isCircuitSlotEnabled()) return
		slotCircuits[index].setStackInSlot(0, if (value < 0) ItemStack.EMPTY else IntCircuitBehaviour.stack(value))
	}

	internal fun attachBufferConfigurators(configuratorPanel: ConfiguratorPanel) {
		val player = configuratorPanel.player

		configuratorPanel.attachConfigurators(
			ButtonConfigurator(GuiTextures.group(GuiTextures.BUTTON, GuiTextures.REFUND_OVERLAY), {
				if (player.level().isClientSide()) {
					rpcToServer("refundMEPatternBufferContents")
				}
			}).setTooltips(listOf(Component.translatable("gui.gtpm.refund_all.desc"))),
		)
		if (isCircuitSlotEnabled()) {
			configuratorPanel.attachConfigurators(
				CircuitFancyConfigurator(
					this@MEPatternBufferPartMachine,
				),
			)
		}
		configuratorPanel.attachConfigurators(
			FancyInvConfigurator(
				shareInventory.storage,
				Component.translatable("gui.gtpm.share_inventory.title"),
			)
				.setTooltips(
					listOf(
						Component.translatable("gui.gtpm.share_inventory.desc.0"),
						Component.translatable("gui.gtpm.share_inventory.desc.1"),
					),
				),
		)
		configuratorPanel.attachConfigurators(
			FancyTankConfigurator(
				shareTank.getStorages(),
				Component.translatable("gui.gtpm.share_tank.title"),
			)
				.setTankClickHandler { tankIndex, event ->
					if (!player.level().isClientSide() ||
						FluidUtil.getFluidHandler(player.containerMenu.getCarried()).isEmpty()
					) {
						return@setTankClickHandler false
					}
					rpcToServer("clickMEPatternBufferShareTank", tankIndex, event.isShiftDown)
					true
				}
				.setTooltips(
					listOf(
						Component.translatable("gui.gtpm.share_tank.desc.0"),
						Component.translatable("gui.gtpm.share_inventory.desc.1"),
					),
				),
		)
	}

	companion object {
		const val STANDARD_PATTERN_COUNT: Int = 27
	}
}
