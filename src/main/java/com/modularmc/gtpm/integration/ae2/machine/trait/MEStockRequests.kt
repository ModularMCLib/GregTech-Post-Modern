package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.GTPM

import net.minecraft.world.level.Level

import appeng.api.networking.crafting.CalculationStrategy
import appeng.api.networking.crafting.ICraftingPlan
import appeng.api.networking.crafting.ICraftingService
import appeng.api.networking.crafting.ICraftingSimulationRequester
import appeng.api.networking.security.IActionSource
import appeng.api.stacks.AEKey
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap

import java.util.concurrent.ExecutionException
import java.util.concurrent.Future

/** 每个舱室同一时间只提交一次 AE 异步计算。产物先送入网络，再补充到普通输入。*/
class MEStockRequests {
	private val deficits = Object2LongOpenHashMap<AEKey>()
	private var planning: Future<ICraftingPlan>? = null
	private var service: ICraftingService? = null
	private var key: AEKey? = null
	private var next = 0

	fun add(key: AEKey, amount: Long) {
		deficits.addTo(key, amount)
	}

	fun cancel() {
		deficits.clear()
		cancelPlan()
	}

	private fun cancelPlan() {
		planning?.cancel(true)
		planning = null
		service = null
		key = null
	}

	fun update(level: Level, crafting: ICraftingService, source: IActionSource) {
		try {
			plan(level, crafting, source)
		} finally {
			deficits.clear()
		}
	}

	private fun plan(level: Level, crafting: ICraftingService, source: IActionSource) {
		val future = planning
		if (future != null) {
			val plannedKey = checkNotNull(key)
			if (service !== crafting || deficits.getLong(plannedKey) <= 0 || crafting.isRequesting(plannedKey)) {
				cancelPlan()
			} else if (!future.isDone) {
				return
			} else {
				try {
					if (future.isCancelled) return
					val plan = future.get()
					if (!plan.simulation() && plannedKey == plan.finalOutput().what() && plan.finalOutput()
							.amount() <= deficits.getLong(plannedKey)
					) {
						crafting.submitJob(plan, null, null, false, source)
					}
				} catch (interrupted: InterruptedException) {
					Thread.currentThread().interrupt()
				} catch (failure: ExecutionException) {
					GTPM.LOGGER.warn("AE crafting calculation failed for {}", key, failure.cause)
				} finally {
					cancelPlan()
				}
				return
			}
		}
		if (deficits.isEmpty()) return
		val start = Math.floorMod(next, deficits.size)
		for (round in 0..1) {
			var i = 0
			for (entry in deficits.object2LongEntrySet()) {
				if (if (round == 0) i++ < start else i++ >= start) continue
				val candidate = entry.key
				if (entry.getLongValue() <= 0 || crafting.isRequesting(candidate) || !crafting.isCraftable(candidate)) continue
				service = crafting
				key = candidate
				next = i
				planning = crafting.beginCraftingCalculation(
					level,
					ICraftingSimulationRequester { source },
					candidate,
					entry.getLongValue(),
					CalculationStrategy.CRAFT_LESS,
				)
				return
			}
		}
	}
}
