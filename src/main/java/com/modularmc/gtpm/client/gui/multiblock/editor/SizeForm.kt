package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint
import com.modularmc.gtpm.client.gui.multiblock.editor.SizeExpression.Companion.parse
import com.modularmc.gtpm.client.gui.multiblock.editor.SizeExpression.Companion.render

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Consumer
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "size",
			source = "Size",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "尺寸约束")],
		), Variant(
			id = "lhs",
			source = "Left side",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "左侧表达式")],
		), Variant(
			id = "rhs",
			source = "Right side",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "右侧表达式")],
		), Variant(
			id = "comparison",
			source = "Comparison",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "比较方式")],
		), Variant(
			id = "expression",
			source = "Custom expression",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自定义表达式")],
		), Variant(
			id = "expression_tip",
			source = "Use width, height, depth, [parameter], integers and + - * / ( ). Division rounds down.",
			translations = [
				Translation(
					locale = MinecraftLocale.ZH_CN,
					text = "可用 width、height、depth、[参数名]、整数和 + - * / ( )，除法向下取整。",
				),
			],
		), Variant(
			id = "expression_error",
			source = "Invalid expression at character %s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "表达式第 %s 个字符有误。")],
		), Variant(
			id = "parameter_missing",
			source = "Unknown measurement [%s]. Check the size constraint.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "找不到测量参数 [%s]，请检查尺寸约束。")],
		),
	],
)
internal object SizeForm {
	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val labels = ObjectArrayList<String>()
		for (rule in draft.sizeConstraints) {
			labels.add(
				render(rule.left) + " " + rule.comparison.symbol + " " +
					render(rule.right),
			)
		}
		val selected = if (index < labels.size) index else -1
		form.target(labels, selected)
		val current = if (selected < 0) null else draft.sizeConstraints.get(selected)
		val values = ObjectArrayList.of<String>("", "width", "height", "depth")
		for (measure in draft.measurements) values.add("[" + measure.parameter + "]")
		val left = expression(
			form,
			RuleForm.tr("lhs"),
			values,
			if (current == null) "height" else render(current.left),
		)
		val comparison = form.choice<PatternSizeConstraint.Comparison>(
			RuleForm.tr("comparison"),
			ObjectList.of<PatternSizeConstraint.Comparison>(*PatternSizeConstraint.Comparison.values()),
			if (current == null) PatternSizeConstraint.Comparison.GREATER_OR_EQUAL else current.comparison,
			Function { op: PatternSizeConstraint.Comparison -> Component.literal(op.symbol) },
		)
		val right = expression(
			form,
			RuleForm.tr("rhs"),
			values,
			if (current == null) "1" else render(current.right),
		)
		val message = form.field(RuleForm.tr("message"), if (current == null) "" else current.message)
		if (current != null) form.removeRule(Supplier { change(draft, selected, null) })
		return Supplier {
			change(
				draft,
				selected,
				PatternSizeConstraint(
					parse(left.getText()),
					comparison.getValue()!!,
					parse(right.getText()),
					message.getText().trim(),
				),
			)
		}
	}

	private fun expression(form: RuleForm, label: Component, values: ObjectList<String>, text: String): GTTextFieldElement {
		val picker: Selector<String> = form.select<String>(
			label,
			values,
			if (values.contains(text)) text else "",
			Function { name: String ->
				if (name.isEmpty()) {
					RuleForm.tr("expression")
				} else if (name.startsWith(
						"[",
					)
				) {
					Component.literal(name)
				} else {
					RuleForm.tr(name)
				}
			},
		)
		val input = form.field(null, text)
		input.setTextResponder(
			Consumer { value: String? ->
				picker.setValue(if (values.contains(value)) value else "", false)
				form.edited()
			},
		)
		picker.setOnValueChanged(
			Consumer { value: String? ->
				if (!value!!.isEmpty()) {
					input.setText(value, true)
				} else {
					input.focus()
				}
			},
		)
		return input
	}

	fun change(draft: PatternDefinition, index: Int, value: PatternSizeConstraint?): PatternDefinition {
		val rules = ObjectArrayList<PatternSizeConstraint>(draft.sizeConstraints)
		if (value == null) {
			rules.removeAt(index)
		} else if (index < 0) {
			rules.add(value)
		} else {
			rules.set(index, value)
		}
		return draft.copy(
			draft.key, draft.axes, draft.orientation, draft.origin,
			draft.parameters, draft.fragments, draft.predicates, draft.body,
			draft.constraints,
			draft.measurements, rules,
		)
	}
}
