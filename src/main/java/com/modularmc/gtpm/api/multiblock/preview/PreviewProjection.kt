package com.modularmc.gtpm.api.multiblock.preview

import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchResolution
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.autobuild.plan.MergedPlanCell
import com.modularmc.gtpm.api.multiblock.autobuild.plan.StructurePlan
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Cell
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Contribution
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Material
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Mode
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.RenderInfo
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Structure
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.StructureAmount

import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Strip execution-only predicates, sessions and callbacks from a batch before synchronizing it. */
internal object PreviewProjection {
	fun create(id: ResourceLocation, plan: BatchPlan, resolved: BatchResolution?): ResolvedStructure {
		val order = plan.executionOrder()
		return ResolvedStructure(
			id,
			plan.fingerprint.toULong().toString(16),
			resolved != null,
			structures(plan),
			cells(plan, order),
			materials(order, resolved),
		)
	}

	private fun structures(plan: BatchPlan): ObjectList<Structure> {
		val modes = Object2ObjectLinkedOpenHashMap<String, Mode>()
		for (index in plan.demolitionPlans.indices.reversed()) modes[plan.demolitionPlans[index].structureName] = Mode.DEMOLISH
		for (structure in plan.buildPlans) modes[structure.structureName] = Mode.BUILD
		return ObjectImmutableList(modes.object2ObjectEntrySet().mapTo(ObjectArrayList()) { Structure(it.key, it.value) })
	}

	private fun cells(plan: BatchPlan, order: ObjectList<StructurePlan>): ObjectList<Cell> {
		val index = Object2IntLinkedOpenHashMap<String>()
		for (i in order.indices) index.put(order[i].structureName, i)
		val merged = ObjectArrayList(plan.mergedCells.values)
		merged.sortWith(compareBy<MergedPlanCell> { it.relativePos.y }.thenBy { it.relativePos.x }.thenBy { it.relativePos.z })
		val result = ObjectArrayList<Cell>(merged.size)
		for (cell in merged) {
			val parts = cell.contributors.mapTo(ObjectArrayList(cell.contributors.size)) { part ->
				Contribution(
					part.structureName, part.cellKey, part.relativePos, part.blockState, part.action, part.requiredDirection,
					RenderInfo(part.blockInfo), part.hatchReplaceable, part.observedState?.takeUnless { it.isAir },
				)
			}
			if (parts.size > 1) parts.sortWith(compareBy { index.getOrDefault(it.structureName, Int.MAX_VALUE) })
			result.add(Cell(cell.relativePos, cell.worldPos, ObjectImmutableList(parts), cell.conflict()))
		}
		return ObjectImmutableList(result)
	}

	private class Demand {
		var count = 0L
		val byStructure = Object2LongLinkedOpenHashMap<String>()
	}

	/** Only recipe previews group alternatives. Bound rows correspond to exactly one material key. */
	private fun materials(order: ObjectList<StructurePlan>, resolved: BatchResolution?): ObjectList<Material> {
		val rows = Object2ObjectLinkedOpenHashMap<ObjectList<MaterialKey>, Demand>()
		for (structure in order) {
			val remaining = Object2LongLinkedOpenHashMap(structure.materials)
			for (cell in structure.cells) {
				if (cell.action != CellAction.PLACE) continue
				val key = cell.materialKey ?: continue
				check(remaining.addTo(key, -1) > 0) { "Resolved material totals do not match placement cells" }
				val group = if (resolved == null && cell.tierGroups.isEmpty() && cell.materialCandidates.isNotEmpty()) {
					cell.materialCandidates
				} else {
					ObjectList.of(key)
				}
				val demand = rows.getOrPut(group) { Demand() }
				demand.count++
				demand.byStructure.addTo(structure.structureName, 1L)
			}
			check(remaining.values.longStream().allMatch { it == 0L }) { "Unprojected material demand" }
		}
		if (resolved != null) check(rows.size == resolved.materials.size) { "Material allocation count does not match preview" }
		val result = ObjectArrayList<Material>(rows.size)
		for ((group, demand) in rows) {
			val allocation = resolved?.materials?.getValue(group.first())
			if (allocation != null) {
				check(
					allocation.required == demand.count && (
						allocation.unlimited ||
							allocation.allocatedBySource.longStream().sum() == demand.count - allocation.missing
						),
				) {
					"Allocated and missing amounts do not match demand"
				}
			}
			val amounts = demand.byStructure.object2LongEntrySet().mapTo(ObjectArrayList()) { StructureAmount(it.key, it.longValue) }
			result.add(
				Material(
					ObjectImmutableList(group.mapTo(ObjectArrayList(group.size)) { it.prototype() }),
					demand.count,
					allocation?.available ?: 0,
					allocation?.missing ?: 0,
					allocation?.unlimited == true,
					ObjectImmutableList(amounts),
				),
			)
		}
		return ObjectImmutableList(result)
	}
}
