package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.ResolutionContext
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CandidateExpansion.UnresolvedCell
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlanAssembly.concat
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlanAssembly.hash

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongImmutableList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectCollection
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Mutable planning state for one batch. The source snapshots never change during candidate search. */
class MaterialAllocation private constructor(
	private val stock: ObjectList<Object2LongMap<MaterialKey>>,
	private val fingerprints: LongList,
	@JvmField val unlimited: Boolean
) {
	private val virtualWorld = Object2ObjectOpenHashMap<BlockPos, BlockState>()
	private var remaining = stock

	// Work on a copy so a failed structure cannot reserve materials needed by a later one.
	fun commitStructure(cells: ObjectList<PlannedCell>): PlannedCell? {
		if (unlimited) return null
		val working = copyRemaining()
		for (cell in cells) {
			if (cell.action != CellAction.PLACE) continue
			val key = cell.materialKey ?: continue
			val source = working.firstOrNull { it.getLong(key) > 0 } ?: return cell
			source.put(key, source.getLong(key) - 1)
		}
		remaining = working
		return null
	}

	fun sourceFingerprints(): LongList = fingerprints

	fun resolveAllocations(
		demolitions: ObjectList<StructurePlan>,
		builds: ObjectList<StructurePlan>
	): Object2ObjectMap<MaterialKey, BatchResolution.MaterialAllocation> {
		val required = Object2LongLinkedOpenHashMap<MaterialKey>()
		for (plan in concat(demolitions, builds)) {
			for (entry in plan.materials.object2LongEntrySet()) {
				required.put(entry.key, Math.addExact(required.getLong(entry.key), entry.longValue))
			}
		}
		val result = Object2ObjectLinkedOpenHashMap<MaterialKey, BatchResolution.MaterialAllocation>(required.size)
		for (entry in required.object2LongEntrySet()) {
			val bySource = LongArrayList(stock.size)
			var missing = entry.longValue
			var available = 0L
			for (source in stock) {
				val count = source.getLong(entry.key)
				available += minOf(count, Long.MAX_VALUE - available)
				val assigned = minOf(missing, count)
				bySource.add(assigned)
				missing -= assigned
			}
			result[entry.key] = BatchResolution.MaterialAllocation(
				entry.longValue, bySource, available, if (unlimited) 0L else missing, unlimited
			)
		}
		return Object2ObjectMaps.unmodifiable(result)
	}

	fun copyRemaining(): ObjectList<Object2LongMap<MaterialKey>> =
		remaining.mapTo(ObjectArrayList(remaining.size)) { Object2LongLinkedOpenHashMap(it) }

	fun applyVirtualWorld(cells: ObjectList<UnresolvedCell>): ObjectList<UnresolvedCell> {
		if (virtualWorld.isEmpty()) return cells
		return cells.stream().map { cell ->
			virtualWorld[cell.relativePos]?.let(cell::withObservedState) ?: cell
		}.collect(ObjectImmutableList.toList())
	}

	fun applyPlan(plan: StructurePlan) {
		if (!plan.valid()) return
		for (cell in plan.cells) {
			virtualWorld[cell.relativePos] = when (cell.action) {
				CellAction.PLACE, CellAction.UPDATE_DIRECTION, CellAction.CONTROLLER -> cell.blockState
				CellAction.KEEP, CellAction.SKIP -> {
					check(cell.observedState != null || cell.worldPos == null) { "No observed state for ${cell.cellKey}" }
					cell.observedState ?: cell.blockState
				}
				CellAction.CLEAR_FOR_AIR, CellAction.DEMOLISH_CANDIDATE -> Blocks.AIR.defaultBlockState()
				CellAction.IGNORE_ANY -> continue
			}
		}
	}

	companion object {
		@JvmStatic
		fun create(
			sources: ObjectList<MaterialRequest.Result>,
			keys: ObjectCollection<MaterialKey>,
			context: ResolutionContext,
			hasBuild: Boolean
		): MaterialAllocation {
			if (!hasBuild || context.unlimitedMaterials || context.player?.isCreative == true) {
				return MaterialAllocation(ObjectList.of(), LongList.of(), true)
			}
			val stock = ObjectArrayList<Object2LongMap<MaterialKey>>(sources.size)
			val fingerprints = LongArrayList(sources.size)
			for (binding in sources) {
				val source = binding.source
				val snapshot = source.availability(keys)
				fingerprints.add(hash(binding.providerId.hashCode().toLong(), source.planFingerprint(keys, snapshot)))
				stock.add(Object2LongLinkedOpenHashMap(snapshot.available))
			}
			return MaterialAllocation(stock, LongImmutableList(fingerprints), false)
		}
	}
}
