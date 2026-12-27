package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Argument
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Repeat
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Repeat.Count
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternRepeatDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternModuleSlot
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternModuleSlot.*

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import it.unimi.dsi.fastutil.chars.CharLinkedOpenHashSet
import it.unimi.dsi.fastutil.chars.CharSet
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** A section is one declaration. All instances of a repeat share its source cells. */
@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object DraftGeometry {
	private fun walk(node: PatternNode, visit: (PatternNode) -> Unit) {
		visit(node)
		when (node) {
			is PatternNode.Sequence -> node.children.forEach { walk(it, visit) }
			is PatternNode.Choice -> node.alternatives.forEach { walk(it.node, visit) }
			is Repeat -> walk(node.body, visit)
			is PatternNode.Placed -> walk(node.body, visit)
			is Fixed, is PatternNode.Fragment, is PatternNode.Assembly -> Unit
		}
	}

	@JvmStatic
	fun nodes(draft: PatternDefinition): ObjectList<PatternNode> {
		val result = ObjectArrayList<PatternNode>()
		walk(draft.body, result::add)
		draft.fragments.values.forEach { walk(it.body, result::add) }
		return result
	}

	fun symbols(body: PatternNode): CharSet {
		val tokens = CharLinkedOpenHashSet()
		walk(body) { node ->
			if (node is Fixed) for (layer in node.layers) for (row in layer) for (symbol in row) tokens.add(symbol)
		}
		return tokens
	}

	/** Replace by identity so equal slices in different parts of the tree remain independent. */
	@JvmStatic
	fun replace(draft: PatternDefinition, target: PatternNode, replacement: PatternNode): PatternDefinition = rewrite(draft) { if (it === target) replacement else null }

	/** A batch of template edits rebuilds the tree and module bindings just once. */
	fun rewrite(draft: PatternDefinition, replace: (PatternNode) -> PatternNode?): PatternDefinition {
		fun rewrite(node: PatternNode): PatternNode {
			replace(node)?.let { return it }
			return when (node) {
				is PatternNode.Sequence -> node.copy(children = node.children.mapTo(ObjectArrayList(), ::rewrite))
				is PatternNode.Choice -> node.copy(alternatives = node.alternatives.mapTo(ObjectArrayList()) { it.copy(node = rewrite(it.node)) })
				is Repeat -> node.copy(body = rewrite(node.body))
				is PatternNode.Placed -> node.copy(body = rewrite(node.body))
				is Fixed, is PatternNode.Fragment, is PatternNode.Assembly -> node
			}
		}
		val fragments = Object2ObjectLinkedOpenHashMap(draft.fragments)
		for ([key, fragment] in draft.fragments) fragments[key] = fragment.copy(body = rewrite(fragment.body))
		return DraftModules.rebind(draft.copy(body = rewrite(draft.body), fragments = fragments))
	}

	@field:Trans(source = "Choose layers 1 to %s in this section.", translations = [Translation(MinecraftLocale.ZH_CN, "请选择本区段第 1 至 %s 层。")])
	private const val SLICE_BOUNDS = "slice_bounds"

	@field:Trans(source = "Choose layers that exclude the controller.", translations = [Translation(MinecraftLocale.ZH_CN, "重复段不能包含主机，请调整层范围。")])
	private const val REPEAT_ORIGIN = "repeat_origin"

	@JvmStatic
	fun repeat(draft: PatternDefinition, section: Fixed, axis: PatternDirection, first: Int, last: Int, id: String, minimum: Int, maximum: Int, count: Count): PatternDefinition {
		val extent = when {
			axis.isDepth() -> section.depth()
			axis.isHeight() -> section.height()
			else -> section.width()
		}
		require(first in 1..last && last <= extent) { RuleForm.tr(SLICE_BOUNDS, extent).string }
		val body = slice(section, axis, first - 1, last)
		require(body.layers.none { rows -> rows.any { '~' in it || '@' in it } }) { RuleForm.tr(REPEAT_ORIGIN).string }
		val parts = ObjectArrayList<PatternNode>(3)
		if (first > 1) parts.add(slice(section, axis, 0, first - 1))
		parts.add(Repeat(id, axis, PatternRepeatDirection.POSITIVE, minimum, maximum, body, count))
		if (last < extent) parts.add(slice(section, axis, last, extent))
		return replace(draft, section, if (parts.size == 1) parts.first() else PatternNode.Sequence(axis, parts))
	}

	@JvmStatic
	fun face(section: Fixed, direction: PatternDirection): Fixed {
		val last = when {
			direction.isDepth() -> section.depth()
			direction.isHeight() -> section.height()
			else -> section.width()
		}
		val start = if (direction.ordinal % 2 == 0) last - 1 else 0
		return slice(section, direction, start, start + 1)
	}

	private fun slice(section: Fixed, axis: PatternDirection, start: Int, end: Int): Fixed {
		val layers = ObjectArrayList<ObjectList<String>>()
		val depth = if (axis.isDepth()) start until end else section.layers.indices
		for (d in depth) {
			val rows = section.layers[d]
			layers.add(
				when {
					axis.isWidth() -> rows.mapTo(ObjectArrayList()) { it.substring(start, end) }
					axis.isHeight() -> ObjectArrayList(rows.subList(start, end))
					else -> rows
				},
			)
		}
		return Fixed(layers)
	}

	@field:Trans(source = "The largest layout exceeds %s cells.", translations = [Translation(MinecraftLocale.ZH_CN, "最大布局超过 %s 格，请缩小范围。")])
	private const val CELLS_LIMIT = "cells_limit"

	@field:Trans(source = "Too many nested rules.", translations = [Translation(MinecraftLocale.ZH_CN, "规则嵌套过深。")])
	private const val DEPTH_LIMIT = "depth_limit"

	@field:Trans(source = "%s is still used by %s.", translations = [Translation(MinecraftLocale.ZH_CN, "%s 仍被 %s 引用，先解除关联。")])
	private const val IN_USE = "in_use"

	@field:Trans(source = "Counts for %s must stay between %s and %s.", translations = [Translation(MinecraftLocale.ZH_CN, "%s 的计算次数应始终在 %s 到 %s 之间。")])
	private const val COUNT_BOUNDS = "count_bounds"

	@JvmStatic
	fun validate(draft: PatternDefinition, limit: Int) {
		fun cells(node: PatternNode, depth: Int): Long {
			require(depth <= 24) { RuleForm.tr(DEPTH_LIMIT).string }
			val count = when (node) {
				is Fixed -> node.depth().toLong() * node.height() * node.width()

				is PatternNode.Sequence -> node.children.sumOf { cells(it, depth + 1) }

				is Repeat -> {
					val max = (node.maximum as Argument.Constant).value
					val rule = node.count
					if (rule is Count.Dimension) {
						val measurement = draft.measurements.firstOrNull { it.parameter == rule.parameter }
						requireNotNull(measurement) { RuleForm.tr(IN_USE, rule.parameter, node.id).string }
						val min = (node.minimum as Argument.Constant).value
						require(rule.resolve(measurement.minimum) >= min && rule.resolve(measurement.maximum) <= max) {
							RuleForm.tr(COUNT_BOUNDS, node.id, min, max).string
						}
					}
					cells(node.body, depth + 1) * max
				}

				is PatternNode.Choice -> node.alternatives.maxOf { cells(it.node, depth + 1) }

				is PatternNode.Placed -> cells(node.body, depth + 1)

				is PatternNode.Fragment -> cells(draft.fragments.getValue(node.id).body, depth + 1)

				is PatternNode.Assembly -> {
					fun fragment(key: String) = cells(draft.fragments.getValue(key).body, depth + 1)
					cells(node.root, depth + 1) + node.slots.sumOf { slot: PatternModuleSlot ->
						when (slot) {
							is One -> fragment(slot.module.fragment)
							is Optional -> fragment(slot.module.fragment)
							is Chain -> fragment(slot.module.fragment) * slot.maximum
							is OrderedChoice -> slot.alternatives.maxOf { fragment(it.module.fragment) }
						}
					}
				}
			}
			require(count <= limit) { RuleForm.tr(CELLS_LIMIT, limit).string }
			return count
		}
		cells(draft.body, 0)
	}
}
