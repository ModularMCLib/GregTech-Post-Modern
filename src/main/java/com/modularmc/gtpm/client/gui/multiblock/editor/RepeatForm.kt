package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.replace

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "repeat",
			source = "Repeat",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重复")],
		), Variant(
			id = "section",
			source = "Section · W × H × D",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "区段 · 宽 × 高 × 深")],
		), Variant(
			id = "axis",
			source = "Repeat axis",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重复轴")],
		), Variant(
			id = "height",
			source = "Height · bottom to top",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "高度 · 自下向上")],
		), Variant(
			id = "depth",
			source = "Depth · back to front",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "深度 · 从后向前")],
		), Variant(
			id = "width",
			source = "Width · right to left",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "宽度 · 从右向左")],
		), Variant(
			id = "slice",
			source = "First / last layer (from 1)",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "起始层 / 结束层（从 1 开始）")],
		), Variant(
			id = "counts",
			source = "Min / max repetitions",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最少 / 最多重复次数")],
		), Variant(
			id = "slice_bounds",
			source = "Choose layers 1 to %s in this section.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请选择本区段第 1 至 %s 层。")],
		), Variant(
			id = "repeat_origin",
			source = "Choose layers that exclude the controller.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重复段不能包含主机，请调整层范围。")],
		), Variant(
			id = "cells_limit",
			source = "The largest layout exceeds %s cells.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最大布局超过 %s 格，请缩小范围。")],
		), Variant(
			id = "depth_limit",
			source = "Too many nested rules.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "规则嵌套过深。")],
		), Variant(
			id = "count_source",
			source = "Repeat count",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "次数来源")],
		), Variant(
			id = "auto",
			source = "Automatic",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动匹配")],
		), Variant(
			id = "adjust",
			source = "Offset / divisor",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "偏移量 / 除数")],
		), Variant(
			id = "formula",
			source = "Round (measurement + offset) / divisor down.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "次数为（测量值 + 偏移量）÷ 除数，向下取整。")],
		), Variant(
			id = "in_use",
			source = "%s is still used by %s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s 仍被 %s 引用，先解除关联。")],
		), Variant(
			id = "count_bounds",
			source = "Counts for %s must stay between %s and %s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s 的计算次数应始终在 %s 到 %s 之间。")],
		),
	],
)
internal object RepeatForm {
	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val nodes = nodes(draft)
		val repeats = ObjectArrayList<PatternNode.Repeat>()
		val sections = ObjectArrayList<Fixed>()
		val names = ObjectArrayList<String>()
		for (node in nodes) {
			if (node is PatternNode.Repeat) {
				repeats.add(node)
				names.add(node.id)
			} else if (node is Fixed) {
				sections.add(node)
			}
		}
		val selected = if (index < repeats.size) index else -1
		form.target(names, selected)
		if (selected >= 0) {
			val repeat = repeats.get(selected)
			val min = repeat.minimum as PatternNode.Argument.Constant<Int>
			val max = repeat.maximum as PatternNode.Argument.Constant<Int>
			val range = form.bounds(RuleForm.tr("counts"), min.value, max.value, 0, 128)
			val count = count(form, draft, repeat.count)
			form.removeRule(Supplier { replace(draft, repeat, repeat.body) })
			return Supplier {
				val times = range.read(0, 128)
				replace(
					draft,
					repeat,
					repeat.copy(
						repeat.id,
						repeat.axis,
						repeat.direction,
						PatternNode.Argument.Constant<Int>(times[0]),
						PatternNode.Argument.Constant<Int>(times[1]),
						repeat.body,
						count.get(),
					),
				)
			}
		}
		val id = form.field(RuleForm.tr("name"), "repeat_" + (repeats.size + 1))
		val part: Supplier<Fixed> = form.section(sections)
		val axis = form.choice<PatternDirection>(
			RuleForm.tr("axis"),
			ObjectList.of<PatternDirection>(
				PatternDirection.UP,
				PatternDirection.FRONT,
				PatternDirection.LEFT,
			),
			PatternDirection.UP,
			Function { value: PatternDirection ->
				RuleForm.tr(
					if (value.isHeight()) {
						"height"
					} else if (value.isDepth()) {
						"depth"
					} else {
						"width"
					},
				)
			},
		)
		val layer = Math.min(2, sections.first().height())
		val span = form.bounds(RuleForm.tr("slice"), layer, layer, 1, 128)
		val range = form.bounds(RuleForm.tr("counts"), 1, 4, 0, 128)
		val count = count(form, draft, PatternNode.Repeat.Count.Auto)
		return Supplier {
			val name: String = RuleForm.identifier(id)
			require(!names.contains(name)) { RuleForm.tr("duplicate", name).string }
			val slices = span.read(1, 128)
			val times = range.read(0, 128)
			DraftGeometry.repeat(
				draft, part.get(), axis.getValue()!!,
				slices[0], slices[1], name, times[0], times[1], count.get(),
			)
		}
	}

	private fun count(form: RuleForm, draft: PatternDefinition, current: PatternNode.Repeat.Count): Supplier<PatternNode.Repeat.Count> {
		if (draft.measurements.isEmpty()) return Supplier { PatternNode.Repeat.Count.Auto }
		val parameters = ObjectArrayList<String>()
		parameters.add("")
		for (measurement in draft.measurements) parameters.add(measurement.parameter)
		val binding = if (current is PatternNode.Repeat.Count.Dimension) current else null
		val parameter: Selector<String> = form.choice<String>(
			RuleForm.tr("count_source"),
			parameters,
			if (binding == null) "" else binding.parameter,
			Function { name: String -> if (name.isEmpty()) RuleForm.tr("auto") else Component.literal(name) },
		)
		val fields = form.bounds(
			RuleForm.tr("adjust"),
			if (binding == null) 0 else binding.offset,
			if (binding == null) 1 else binding.divisor,
			-128,
			128,
			upperMin = 1,
		)
		fields.lower.style.tooltips(RuleForm.tr("formula"))
		fields.upper.style.tooltips(RuleForm.tr("formula"))
		form.visibleWhen(BooleanSupplier { !parameter.getValue()!!.isEmpty() })
		return Supplier {
			if (parameter.getValue()!!.isEmpty()) {
				PatternNode.Repeat.Count.Auto
			} else {
				PatternNode.Repeat.Count.Dimension(
					parameter.getValue()!!,
					RuleForm.integer(fields.lower, -128, 128),
					RuleForm.integer(fields.upper, 1, 128),
				)
			}
		}
	}
}
