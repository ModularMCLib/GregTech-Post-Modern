package com.modularmc.gtpm.integration.ae2.slot

import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec.Context
import com.modularmc.gtpm.api.sync_system.FieldCodecs

import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient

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

/** A configured ME input with a target and its currently visible stock. */
abstract class ExportOnlyAESlot(@JvmField protected var config: GenericStack?, @JvmField protected var stock: GenericStack?) : IConfigurableSlot {
	constructor() : this(null, null)

	@JvmField
	protected var onContentsChanged: Runnable = Runnable {}

	fun getOnContentsChanged(): Runnable = onContentsChanged

	fun setOnContentsChanged(listener: Runnable) {
		onContentsChanged = listener
	}

	override fun getConfig(): GenericStack? = config

	override fun setConfig(value: GenericStack?) {
		config = value
	}

	override fun getStock(): GenericStack? = stock

	override fun setStock(value: GenericStack?) {
		stock = value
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

	/** Debits local stock. Stocking slots override this to debit the live network instead. */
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

	protected abstract fun addStack(stack: GenericStack)

	companion object {
		init {
			FieldCodecs.registerContextual(
				ExportOnlyAESlot::class.java,
				object : ContextualFieldCodec<ExportOnlyAESlot> {
					override fun codec(context: Context<ExportOnlyAESlot>): Codec<ExportOnlyAESlot> = ExportOnlyAESlot.codec(context)
				},
			)
		}

		/** Replaces a complete decoded slot state before notifying its listener. */
		@JvmStatic
		fun <T : ExportOnlyAESlot> codec(context: Context<T>): Codec<T> = RecordCodecBuilder.create { instance ->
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

		/** Tracks amounts already reserved by earlier simulated ingredients in the same call. */
		@JvmStatic
		fun extractBulk(inventory: Array<out ExportOnlyAESlot>, demands: List<Content>, simulate: Boolean): List<Content> {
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
