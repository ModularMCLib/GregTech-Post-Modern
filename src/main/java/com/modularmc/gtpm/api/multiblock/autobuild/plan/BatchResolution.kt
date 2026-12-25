package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey

import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.Object2ObjectMap

/** The plan and its inventory snapshot are always produced by the same resolution. */
@JvmRecord
data class BatchResolution(
	val plan: BatchPlan,
	val materials: Object2ObjectMap<MaterialKey, MaterialAllocation>
) {
	/** Available stock includes surplus. Only the assigned amounts may be consumed. */
	@JvmRecord
	data class MaterialAllocation(
		val required: Long,
		val allocatedBySource: LongList,
		val available: Long,
		val missing: Long,
		val unlimited: Boolean
	)
}
