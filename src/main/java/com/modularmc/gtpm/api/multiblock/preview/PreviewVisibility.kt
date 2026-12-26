package com.modularmc.gtpm.api.multiblock.preview

import it.unimi.dsi.fastutil.ints.IntAVLTreeSet
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Navigation belongs to a single preview window. Changing layers never changes the build request. */
class PreviewVisibility(preview: ResolvedStructure) {
	private val layers = IntArrayList()
	var preview = preview
		private set
	var viewRevision = 0L
		private set
	var focusedStructure: String? = null
		private set
	var visibleLayer = 0
		private set
	var isAllLayers = true
		private set
	var isHighlightHatches = false

	init {
		updateLayers()
	}

	fun replace(snapshot: ResolvedStructure) {
		preview = snapshot
		updateLayers()
		viewRevision++
	}

	private fun updateLayers() {
		if (focusedStructure != null && preview.structures.none { it.name == focusedStructure }) focusedStructure = null
		val available = IntAVLTreeSet()
		for (cell in preview.cells) available.add(cell.relativePos.y)
		layers.clear()
		layers.addAll(available)
		if (!isAllLayers && visibleLayer !in layers) isAllLayers = true
	}

	fun focus(structure: String?) {
		require(structure == null || preview.structures.any { it.name == structure }) { "Unknown preview structure: $structure" }
		focusedStructure = structure
		viewRevision++
	}

	fun focusNext() {
		val index = preview.structures.indexOfFirst { it.name == focusedStructure }
		focus(preview.structures.getOrNull(index + 1)?.name)
	}

	/** The overview sits between the first and last available (possibly sparse) Y coordinates. */
	fun stepLayer(delta: Int) {
		val current = if (isAllLayers) 0 else layers.indexOf(visibleLayer) + 1
		val next = Math.floorMod(current.toLong() + delta, layers.size + 1)
		if (next == 0) showAllLayers() else showLayer(layers.getInt(next - 1))
	}

	fun showLayer(y: Int) {
		require(y in layers) { "Unknown preview layer $y" }
		visibleLayer = y
		isAllLayers = false
		viewRevision++
	}

	fun showAllLayers() {
		isAllLayers = true
		viewRevision++
	}

	fun copyNavigationFrom(other: PreviewVisibility) {
		focusedStructure = other.focusedStructure
		isHighlightHatches = other.isHighlightHatches
		visibleLayer = other.visibleLayer
		isAllLayers = other.isAllLayers
		replace(preview)
	}

	fun visibleCells(): ObjectList<ResolvedStructure.Cell> = if (isAllLayers) {
		preview.cells
	} else {
		preview.cells.stream().filter { it.relativePos.y == visibleLayer }.collect(ObjectImmutableList.toList())
	}

	fun isFocused(cell: ResolvedStructure.Cell): Boolean = focusedStructure == null || cell.contributions.any { it.structureName == focusedStructure }
}
