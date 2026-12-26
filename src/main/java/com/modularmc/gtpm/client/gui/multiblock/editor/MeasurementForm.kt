package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternParameter
import com.modularmc.gtpm.api.multiblock.pattern.model.measurement.PatternMeasurement
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.predicate

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "measure",
			source = "Measure",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "测量")],
		), Variant(
			id = "parameter",
			source = "Parameter",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "参数名")],
		), Variant(
			id = "start",
			source = "Start · W / H / D from controller",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "起点 · 相对主机的宽 / 高 / 深")],
		), Variant(
			id = "distance",
			source = "Min / max distance",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最短 / 最长距离")],
		), Variant(
			id = "until",
			source = "Stop at first match",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "遇到此谓词时停止")],
		), Variant(
			id = "measure_help",
			source = "Use this parameter in a repeat or a size constraint.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "此参数可用于重复次数和尺寸约束。")],
		),
	],
)
internal object MeasurementForm {
	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val measurements = draft.measurements
		val ids =
			measurements.stream().map<String>(PatternMeasurement::parameter).collect(ObjectArrayList.toList<String>())
		val selected = if (index < measurements.size) index else -1
		form.target(ids, selected)
		val current = if (selected < 0) null else measurements.get(selected)
		val name = form.field(
			RuleForm.tr("parameter"),
			if (current == null) "distance_" + (ids.size + 1) else current.parameter,
		)
		name.setActive(current == null)
		name.style.tooltips(RuleForm.tr("measure_help"))
		val direction: Selector<PatternDirection> = form.direction(
			RuleForm.tr("dir"),
			if (current == null) PatternDirection.UP else current.direction,
		)
		val start: Supplier<PatternOrigin.Offset> = form.offset(
			RuleForm.tr("start"),
			if (current == null) PatternOrigin.Offset(0, 0, 0) else current.start,
		)
		val range = form.bounds(
			RuleForm.tr("distance"),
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
			PredicateForm.symbol(form, RuleForm.tr("until"), draft, initial, false)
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
