package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.replace

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object RepeatForm {
	@field:Trans(source = "Repeat axis", translations = [Translation(MinecraftLocale.ZH_CN, "重复轴")])
	private const val AXIS = "axis"

	@field:Trans(source = "First / last layer (from 1)", translations = [Translation(MinecraftLocale.ZH_CN, "起始层 / 结束层（从 1 开始）")])
	private const val SLICE = "slice"

	@field:Trans(source = "Min / max repetitions", translations = [Translation(MinecraftLocale.ZH_CN, "最少 / 最多重复次数")])
	private const val COUNTS = "counts"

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
			val range = form.bounds(RuleForm.tr(COUNTS), min.value, max.value, 0, 128)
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
			RuleForm.tr(AXIS),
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
		val span = form.bounds(RuleForm.tr(SLICE), layer, layer, 1, 128)
		val range = form.bounds(RuleForm.tr(COUNTS), 1, 4, 0, 128)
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

	@field:Trans(source = "Repeat count", translations = [Translation(MinecraftLocale.ZH_CN, "次数来源")])
	private const val COUNT_SOURCE = "count_source"

	@field:Trans(source = "Automatic", translations = [Translation(MinecraftLocale.ZH_CN, "自动匹配")])
	private const val AUTO = "auto"

	@field:Trans(source = "Offset / divisor", translations = [Translation(MinecraftLocale.ZH_CN, "偏移量 / 除数")])
	private const val ADJUST = "adjust"

	@field:Trans(source = "Round (measurement + offset) / divisor down.", translations = [Translation(MinecraftLocale.ZH_CN, "次数为（测量值 + 偏移量）÷ 除数，向下取整。")])
	private const val FORMULA = "formula"

	private fun count(form: RuleForm, draft: PatternDefinition, current: PatternNode.Repeat.Count): Supplier<PatternNode.Repeat.Count> {
		if (draft.measurements.isEmpty()) return Supplier { PatternNode.Repeat.Count.Auto }
		val parameters = ObjectArrayList<String>()
		parameters.add("")
		for (measurement in draft.measurements) parameters.add(measurement.parameter)
		val binding = if (current is PatternNode.Repeat.Count.Dimension) current else null
		val parameter: Selector<String> = form.choice<String>(
			RuleForm.tr(COUNT_SOURCE),
			parameters,
			if (binding == null) "" else binding.parameter,
			Function { name: String -> if (name.isEmpty()) RuleForm.tr(AUTO) else Component.literal(name) },
		)
		val fields = form.bounds(
			RuleForm.tr(ADJUST),
			if (binding == null) 0 else binding.offset,
			if (binding == null) 1 else binding.divisor,
			-128,
			128,
			upperMin = 1,
		)
		fields.lower.style.tooltips(RuleForm.tr(FORMULA))
		fields.upper.style.tooltips(RuleForm.tr(FORMULA))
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
