package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.*

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

/** Text notation for the existing bounded integer expression tree. Brackets disambiguate hyphens in parameter IDs. */
@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal class SizeExpression private constructor(private val text: String) {
	private var position = 0
	private var operators = 0

	private fun peek(): Char {
		while (position < text.length && text[position].isWhitespace()) position++
		return text.getOrNull(position) ?: '\u0000'
	}

	private fun invalid(): Nothing = throw IllegalArgumentException(RuleForm.tr(EXPRESSION_ERROR, position + 1).string)

	private fun expression(depth: Int, product: Boolean): PatternIntegerExpression {
		if (depth > 24) invalid()
		var result = if (product) value(depth) else expression(depth, true)
		while (true) {
			val op = peek()
			if (op !in (if (product) "*/" else "+-")) return result
			if (++operators > 24) invalid()
			position++
			val right = if (product) value(depth) else expression(depth, true)
			result = when (op) {
				'+' -> Add(result, right)
				'-' -> Subtract(result, right)
				'*' -> Multiply(result, right)
				else -> FloorDivide(result, right)
			}
		}
	}

	private fun value(depth: Int): PatternIntegerExpression {
		val start = peek()
		if (start == '(') {
			position++
			val inner = expression(depth + 1, false)
			if (peek() != ')') invalid()
			position++
			return inner
		}
		if (start == '[') {
			val end = text.indexOf(']', ++position)
			if (end <= position) invalid()
			val name = text.substring(position, end)
			position = end + 1
			return Parameter(name)
		}
		if (start.isLetter()) {
			val axis = PatternAxis.entries.firstOrNull { text.startsWith(it.name, position, ignoreCase = true) } ?: invalid()
			position += axis.name.length
			return Span(axis)
		}
		val from = position
		if (start == '-') position++
		while (position < text.length && text[position].isDigit()) position++
		return Constant(text.substring(from, position).toIntOrNull() ?: invalid())
	}

	companion object {
		@field:Trans(source = "Invalid expression at character %s.", translations = [Translation(MinecraftLocale.ZH_CN, "表达式第 %s 个字符有误。")])
		private const val EXPRESSION_ERROR = "expression_error"

		@field:Trans(source = "Unknown measurement [%s]. Check the size constraint.", translations = [Translation(MinecraftLocale.ZH_CN, "找不到测量参数 [%s]，请检查尺寸约束。")])
		private const val PARAMETER_MISSING = "parameter_missing"

		@JvmStatic
		fun parse(text: String): PatternIntegerExpression = SizeExpression(text).run {
			val result = expression(0, false)
			peek()
			if (position != text.length) invalid()
			result
		}

		@JvmStatic
		fun render(expr: PatternIntegerExpression): String = when (expr) {
			is Span -> expr.axis.name.lowercase()
			is Parameter -> "[" + expr.name + "]"
			is Constant -> expr.value.toString()
			is Add -> pair(expr.left, "+", expr.right)
			is Subtract -> pair(expr.left, "-", expr.right)
			is Multiply -> pair(expr.left, "*", expr.right)
			is FloorDivide -> pair(expr.left, "/", expr.right)
		}

		private fun pair(a: PatternIntegerExpression, op: String, b: PatternIntegerExpression) = "(${render(a)} $op ${render(b)})"

		@JvmStatic
		fun validate(draft: PatternDefinition) {
			fun check(expr: PatternIntegerExpression) {
				when (expr) {
					is Constant, is Span -> Unit

					is Parameter -> require(draft.parameters.containsKey(expr.name)) { RuleForm.tr(PARAMETER_MISSING, expr.name).string }

					is Add -> {
						check(expr.left)
						check(expr.right)
					}

					is Subtract -> {
						check(expr.left)
						check(expr.right)
					}

					is Multiply -> {
						check(expr.left)
						check(expr.right)
					}

					is FloorDivide -> {
						check(expr.left)
						check(expr.right)
					}
				}
			}
			for (constraint in draft.sizeConstraints) {
				check(constraint.left)
				check(constraint.right)
			}
		}
	}
}
