package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec.Context
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.transfer.BulkResourceHandler

import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient
import net.neoforged.neoforge.transfer.resource.Resource
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

import appeng.api.config.Actionable
import appeng.api.networking.security.IActionSource
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.GenericStack
import appeng.api.storage.MEStorage
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.Optional
import kotlin.math.min

/** 保存目标配置和当前可用库存的 ME 输入槽。 */
abstract class ExportOnlyAESlot<R : Resource>(@JvmField protected var config: GenericStack?, @JvmField protected var stock: GenericStack?) : IConfigurableSlot, BulkResourceHandler<R> {
	constructor() : this(null, null)

	@JvmField
	protected var onContentsChanged: Runnable = Runnable {}

	fun getOnContentsChanged(): Runnable = onContentsChanged

	fun setOnContentsChanged(listener: Runnable) {
		onContentsChanged = listener
	}

	override fun getConfig(): GenericStack? = config

	override fun setConfig(value: GenericStack?) {
		if (config == value) return
		config = value
		onContentsChanged.run()
	}

	override fun getStock(): GenericStack? = stock

	override fun setStock(value: GenericStack?) {
		if (stock == value) return
		stock = value
		onContentsChanged.run()
	}

	fun requestStack(): GenericStack? {
		if (stock?.amount()?.let { it <= 0 } == true) stock = null
		val wanted = config ?: return null
		val held = stock ?: return copy(wanted)
		if (!wanted.what().matches(held) || held.amount() > wanted.amount()) return null
		return copy(wanted, wanted.amount() - held.amount())
	}

	fun exceedStack(): GenericStack? {
		if (stock?.amount()?.let { it <= 0 } == true) stock = null
		val held = stock ?: return null
		val wanted = config
		if (wanted == null || !wanted.what().matches(held)) return copy(held)
		return if (wanted.amount() < held.amount()) copy(held, held.amount() - wanted.amount()) else null
	}

	/** 从本地库存扣料。库存输入槽覆写此方法，直接从 ME 网络扣料。 */
	protected open fun extractAmount(amount: Long, simulate: Boolean): Long {
		val held = stock ?: return 0
		val taken = min(amount, held.amount())
		if (!simulate && taken > 0) setStock(if (taken == held.amount()) null else copy(held, held.amount() - taken))
		return taken
	}

	protected fun extractFromNetwork(storage: MEStorage, source: IActionSource, amount: Long, simulate: Boolean): Long {
		val key = config?.what() ?: return 0
		val held = stock ?: return 0
		if (!key.matches(held)) return 0
		val taken = storage.extract(key, amount, if (simulate) Actionable.SIMULATE else Actionable.MODULATE, source)
		if (!simulate && taken > 0) {
			val remaining = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source)
			setStock(if (remaining == 0L) null else GenericStack(key, remaining))
		}
		return taken
	}

	fun addStack(stack: GenericStack) {
		setStock(stock?.let { GenericStack.sum(it, stack) } ?: stack)
	}

	// MEStorage accepts simulations and final debits. Only the outer transaction may debit the network.
	private var reserved = 0L
	private val journal = object : SnapshotJournal<Long>() {
		override fun createSnapshot() = reserved

		override fun revertToSnapshot(snapshot: Long) {
			reserved = snapshot
		}

		override fun onRootCommit(originalState: Long) {
			val amount = reserved
			reserved = 0
			check(extractAmount(amount, false) == amount) { "ME stock changed during extraction" }
		}
	}

	override fun size() = 1

	override fun getAmountAsLong(index: Int) = (stock?.amount() ?: 0L) - reserved

	override fun getCapacityAsLong(index: Int, resource: R) = Long.MAX_VALUE

	override fun isValid(index: Int, resource: R) = false

	override fun insert(index: Int, resource: R, amount: Long, transaction: TransactionContext) = 0L

	override fun extract(index: Int, resource: R, amount: Long, transaction: TransactionContext): Long {
		if (amount == 0L || resource != getResource(index)) return 0L
		val request = reserved + min(amount, getAmountAsLong(index))
		val available = extractAmount(request, true)
		if (available <= reserved) return 0L
		journal.updateSnapshots(transaction)
		val taken = available - reserved
		reserved = available
		return taken
	}

	companion object {
		init {
			FieldCodecs.registerContextual(
				ExportOnlyAESlot::class.java,
				object : ContextualFieldCodec<ExportOnlyAESlot<*>> {
					override fun codec(context: Context<ExportOnlyAESlot<*>>): Codec<ExportOnlyAESlot<*>> = ExportOnlyAESlot.codec(context)
				},
			)
		}

		/** 先更新解码后的完整槽位状态，再通知监听器。 */
		@JvmStatic
		fun <T : ExportOnlyAESlot<*>> codec(context: Context<T>): Codec<T> = RecordCodecBuilder.create { instance ->
			instance.group(
				GenericStack.CODEC.optionalFieldOf("config").forGetter { slot: T -> Optional.ofNullable(slot.config) },
				GenericStack.CODEC.optionalFieldOf("stock").forGetter { slot: T -> Optional.ofNullable(slot.stock) },
			).apply(instance) { config, stock ->
				val slot = checkNotNull(context.currentValue) { "AE export slot must be initialized" }
				val requestedConfig = config.orElse(null)
				val requestedStock = stock.orElse(null)
				if (slot.config != requestedConfig || slot.stock != requestedStock) {
					slot.config = requestedConfig
					slot.stock = requestedStock
					slot.onContentsChanged.run()
				}
				slot
			}
		}

		/** 记录同一次模拟中前面的配方输入已经预留的数量。 */
		@JvmStatic
		fun extractBulk(inventory: Array<out ExportOnlyAESlot<*>>, demands: List<Content>, simulate: Boolean): List<Content> {
			val reserved = if (simulate && demands.size > 1) LongArray(inventory.size) else null
			var left: ObjectArrayList<Content>? = null
			for (demand in demands) {
				val amount = demand.amount()
				var remaining = amount
				for (i in inventory.indices) {
					if (remaining <= 0) break
					val slot = inventory[i]
					val stock = slot.stock ?: continue
					val held = reserved?.get(i) ?: 0L
					if (stock.amount() <= held) continue
					val key = stock.what()
					val item = demand.content
					if (item is SizedIngredient) {
						if (key !is AEItemKey || !item.ingredient().test(key.toStack())) continue
					} else if (key !is AEFluidKey || !(item as SizedFluidIngredient).ingredient().test(key.toStack(1))) {
						continue
					}
					val request = held + min(remaining, stock.amount() - held)
					val taken = slot.extractAmount(request, simulate)
					if (taken <= held) continue
					reserved?.set(i, taken)
					remaining -= taken - held
				}
				if (remaining == 0L) continue
				if (left == null) left = ObjectArrayList(demands.size)
				left.add(if (remaining == amount) demand else demand.withAmount(remaining))
			}
			return left ?: emptyList()
		}

		@JvmStatic
		fun copy(stack: GenericStack): GenericStack = copy(stack, stack.amount())

		@JvmStatic
		fun copy(stack: GenericStack, amount: Long): GenericStack = GenericStack(stack.what(), amount)
	}
}
