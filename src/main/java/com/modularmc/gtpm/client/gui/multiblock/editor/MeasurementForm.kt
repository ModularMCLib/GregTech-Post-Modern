package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternParameter
import com.modularmc.gtpm.api.multiblock.pattern.model.measurement.PatternMeasurement
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.predicate

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object MeasurementForm {
	@field:Trans(source = "Parameter", translations = [Translation(MinecraftLocale.ZH_CN, "参数名")])
	private const val PARAMETER = "parameter"

	@field:Trans(source = "Start · W / H / D from controller", translations = [Translation(MinecraftLocale.ZH_CN, "起点 · 相对主机的宽 / 高 / 深")])
	private const val START = "start"

	@field:Trans(source = "Min / max distance", translations = [Translation(MinecraftLocale.ZH_CN, "最短 / 最长距离")])
	private const val DISTANCE = "distance"

	@field:Trans(source = "Stop at first match", translations = [Translation(MinecraftLocale.ZH_CN, "遇到此谓词时停止")])
	private const val UNTIL = "until"

	@field:Trans(source = "Use this parameter in a repeat or a size constraint.", translations = [Translation(MinecraftLocale.ZH_CN, "此参数可用于重复次数和尺寸约束。")])
	private const val MEASURE_HELP = "measure_help"

	@field:Trans(source = "Direction", translations = [Translation(MinecraftLocale.ZH_CN, "方向")])
	private const val DIR = "dir"

	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val measurements = draft.measurements
		val ids =
			measurements.stream().map<String>(PatternMeasurement::parameter).collect(ObjectArrayList.toList<String>())
		val selected = if (index < measurements.size) index else -1
		form.target(ids, selected)
		val current = if (selected < 0) null else measurements.get(selected)
		val name = form.field(
			RuleForm.tr(PARAMETER),
			if (current == null) "distance_" + (ids.size + 1) else current.parameter,
		)
		name.setActive(current == null)
		name.style.tooltips(RuleForm.tr(MEASURE_HELP))
		val direction: Selector<PatternDirection> = form.direction(
			RuleForm.tr(DIR),
			if (current == null) PatternDirection.UP else current.direction,
		)
		val start: Supplier<PatternOrigin.Offset> = form.offset(
			RuleForm.tr(START),
			if (current == null) PatternOrigin.Offset(0, 0, 0) else current.start,
		)
		val range = form.bounds(
			RuleForm.tr(DISTANCE),
			if (current == null) 1 else current.minimum,
			if (current == null) 4 else current.maximum,
			0,
			128,
		)
		var initial = if (current == null) 'A' else 0.toChar()
		if (current != null) {
			for (entry in draft.predicates.char2ObjectEntrySet()) {
				if (current.boundary == entry.value) {
					initial = entry.getCharKey()
					break
				}
			}
		}
		val boundary: Supplier<Char> =
			PredicateForm.symbol(form, RuleForm.tr(UNTIL), draft, initial, false)
		if (current != null) form.removeRule(Supplier { change(draft, selected, null) })
		return Supplier {
			val id: String = RuleForm.identifier(checkNotNull(name))
			require(!(current == null && draft.parameters.containsKey(id))) {
				RuleForm.tr("duplicate", id).string
			}
			val limits = range.read(0, 128)
			val key: Char = boundary.get()
			val predicate = if (key.code == 0) current!!.boundary else predicate(draft, key)
			change(
				draft,
				selected,
				PatternMeasurement(
					id,
					id,
					start.get(),
					direction.getValue()!!,
					limits[0],
					limits[1],
					predicate,
				),
			)
		}
	}

	fun change(draft: PatternDefinition, index: Int, value: PatternMeasurement?): PatternDefinition {
		val parameters = Object2ObjectLinkedOpenHashMap<String, PatternParameter>(draft.parameters)
		val measurements = ObjectArrayList<PatternMeasurement>(draft.measurements)
		if (value == null) {
			parameters.remove(measurements.removeAt(index).parameter)
		} else {
			parameters.put(
				value.parameter,
				PatternParameter.IntegerRange(value.minimum, value.maximum),
			)
			if (index < 0) {
				measurements.add(value)
			} else {
				measurements.set(index, value)
			}
		}
		return draft.copy(
			draft.key, draft.axes, draft.orientation, draft.origin, parameters,
			draft.fragments, draft.predicates, draft.body, draft.constraints, measurements,
			draft.sizeConstraints,
		)
	}
}
