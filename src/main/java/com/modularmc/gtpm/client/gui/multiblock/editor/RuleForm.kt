package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.primary
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.styleInput

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement
import com.lowdragmc.lowdraglib2.gui.ui.utils.UIElementProvider
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import org.joml.Vector2f

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.Function
import java.util.function.IntConsumer
import java.util.function.Supplier
import java.util.regex.Pattern

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal class RuleForm(private val panel: MultiblockOptions, private val changed: Runnable, private val focus: IntConsumer, private val remove: Consumer<Supplier<PatternDefinition>>, private val layout: Supplier<MultiblockLayout>) {
	@JvmRecord
	private data class Line(val caption: GTLabelElement?, val fields: Array<out UIElement>, val visible: BooleanSupplier)

	private val lines: ObjectList<Line> = ObjectArrayList<Line>()

	fun notice(caption: Component) {
		line(caption)
	}

	fun edited() {
		changed.run()
	}

	fun visibleWhen(condition: BooleanSupplier) {
		val last = lines.removeLast()
		lines.add(Line(last.caption, last.fields, condition))
	}

	private fun line(caption: Component?, vararg fields: UIElement) {
		lines.add(
			RuleForm.Line(
				if (caption == null) null else panel.caption(caption),
				fields,
				BooleanSupplier { true },
			),
		)
		panel.addScrollViewChildren(*fields)
	}

	/** Rebuild only the trailing controls for the current selection. Earlier inputs keep their focus and values. */
	fun tail(build: Runnable): Runnable {
		val start: Int = lines.size
		build.run()
		return Runnable {
			while (lines.size > start) {
				val row = lines.removeLast()
				if (row.caption != null) panel.removeScrollViewChild(row.caption)
				for (field in row.fields) panel.removeScrollViewChild(field)
			}
			build.run()
			arrange()
		}
	}

	fun arrange() {
		val area = layout.get()
		panel.startRows(area.sidebar)
		val width = panel.rowWidth()
		for (row in lines) {
			val visible = row.visible.getAsBoolean()
			if (row.caption != null) {
				row.caption.setDisplay(visible)
				if (visible) UITemplate.setBounds<GTLabelElement?>(row.caption, 0, panel.nextRow(8), width, 10)
			}
			if (row.fields.size == 0) continue
			val y = if (visible) panel.nextRow(MultiblockLayout.ROW) else 0
			if (row.fields.size == 3 && row.fields[1] is Selector<*>) {
				for (field in row.fields) field.setDisplay(visible)
				UITemplate.setBounds<UIElement>(row.fields[0], 0, y, MultiblockLayout.ROW, MultiblockLayout.ROW)
				UITemplate.setBounds<UIElement>(
					row.fields[1],
					MultiblockLayout.STEP,
					y,
					width - 2 * MultiblockLayout.STEP,
					MultiblockLayout.ROW,
				)
				UITemplate.setBounds<UIElement>(
					row.fields[2],
					width - MultiblockLayout.ROW,
					y,
					MultiblockLayout.ROW,
					MultiblockLayout.ROW,
				)
				continue
			}
			val columns: Int = row.fields.size
			for (i in 0..<columns) {
				val field = row.fields[i]
				field.setDisplay(visible)
				if (!visible) continue
				val left = i * (width + MultiblockLayout.GAP) / columns
				val right = (i + 1) * (width + MultiblockLayout.GAP) / columns - MultiblockLayout.GAP
				UITemplate.setBounds<UIElement>(field, left, y, right - left, MultiblockLayout.ROW)
			}
		}
		panel.finish(area.sideX(), area.top(), area.contentHeight())
	}

	fun section(sections: ObjectList<Fixed>): Supplier<Fixed> {
		val indices: ObjectArrayList<Int> = ObjectArrayList<Int>(sections.size)
		for (i in sections.indices) indices.add(i)
		val part: Selector<Int> = choice<Int>(
			tr(SECTION),
			indices,
			0,
			Function { i: Int ->
				val block = sections.get(i)
				Component.literal(
					(i + 1).toString() + "  ·  " + block.width() + " × " + block.height() + " × " +
						block.depth() + "  ·  " + block.layers.first().first(),
				)
			},
		)
		return Supplier { sections.get(part.getValue()!!) }
	}

	fun target(ids: ObjectList<String>, index: Int) {
		if (ids.isEmpty()) return
		val entries: ObjectArrayList<Int> = ObjectArrayList<Int>(ids.size + 1)
		for (i in -1..<ids.size) entries.add(i)
		val picker: Selector<Int> = select<Int>(
			tr(RULE),
			entries,
			index,
			Function { i: Int -> if (i < 0) tr(NEW) else Component.literal(ids.get(i)) },
		)
		picker.setOnValueChanged(
			Consumer { value: Int? ->
				picker.setValue(index, false)
				focus.accept(value!!)
			},
		)
	}

	fun removeRule(action: Supplier<PatternDefinition>) {
		val button = action(0, 0, 60, tr(REMOVE), Runnable { remove.accept(action) })
		primary(button, true)
		line(null, button)
	}

	fun <T> choice(caption: Component, values: ObjectList<T>, selected: T, label: Function<T, Component>): Selector<T> {
		val picker: Selector<T> = select<T>(caption, values, selected, label)
		picker.setOnValueChanged(
			Consumer { value: T ->
				changed.run()
				arrange()
			},
		)
		return picker
	}

	fun direction(label: Component, value: PatternDirection): Selector<PatternDirection> = choice<PatternDirection>(
		label,
		DIRECTIONS,
		value,
		Function { direction: PatternDirection ->
			tr(
				if (direction == PatternDirection.BACK) "back_dir" else direction.name.lowercase(),
			)
		},
	)

	fun offset(label: Component, value: PatternOrigin.Offset): Supplier<PatternOrigin.Offset> {
		val width = integerInput(tr(WIDTH), value.width, -128, 128)
		val height = integerInput(tr(HEIGHT), value.height, -128, 128)
		val depth = integerInput(tr(DEPTH), value.depth, -128, 128)
		line(label, width, height, depth)
		return Supplier {
			PatternOrigin.Offset(
				integer(depth, -128, 128),
				integer(height, -128, 128),
				integer(width, -128, 128),
			)
		}
	}

	@JvmRecord
	internal data class Bounds(val lower: GTTextFieldElement, val upper: GTTextFieldElement) {
		fun read(min: Int, max: Int): IntArray {
			val first: Int = integer(lower, min, max)
			val last: Int = integer(upper, min, max)
			require(last >= first) { tr(RANGE, min, max).string }
			return intArrayOf(first, last)
		}
	}

	fun bounds(caption: Component, first: Int, last: Int, min: Int, max: Int, upperMin: Int = min): Bounds {
		val bounds = Bounds(integerInput(tr(MIN), first, min, max), integerInput(tr(MAX), last, upperMin, max))
		line(caption, bounds.lower, bounds.upper)
		return bounds
	}

	fun integerField(caption: Component, value: Int, min: Int, max: Int): GTTextFieldElement {
		val input = integerInput(caption, value, min, max)
		line(caption, input)
		return input
	}

	private fun integerInput(caption: Component, value: Int, min: Int, max: Int): GTTextFieldElement {
		val input = GTTextFieldElement.numeric(0, 60, MultiblockLayout.ROW) { it.coerceIn(min.toLong(), max.toLong()) }
		input.setNumbersOnlyInt(min, max)
		return setupInput(input, caption, value.toString())
	}

	fun field(caption: Component?, value: String): GTTextFieldElement {
		val input = input(if (caption == null) tr(EXPRESSION_TIP) else caption, value)
		line(caption, input)
		return input
	}

	private fun input(caption: Component, value: String): GTTextFieldElement {
		val input = GTTextFieldElement(0, 0, 60, MultiblockLayout.ROW).setAnyString()
		return setupInput(input, caption, value)
	}

	private fun setupInput(input: GTTextFieldElement, caption: Component, value: String): GTTextFieldElement {
		input.setText(value, false).setTextResponder { changed.run() }
		input.style.tooltips(caption)
		styleInput(input)
		return input
	}

	fun <T> select(caption: Component?, values: ObjectList<T>, selected: T, label: Function<T, Component>): Selector<T> {
		val picker = object : Selector<T>() {
			private var page = if (values.size > PAGE) values.indexOf(selected) / PAGE else 0

			fun showPage(delta: Int) {
				page = Math.floorMod(page + delta, Math.ceilDiv(values.size, PAGE))
				val start: Int = page * PAGE
				setCandidates(values.subList(start, Math.min(start + PAGE, values.size)))
				if (delta != 0) show()
			}

			override fun updateDialogPosition() {
				super.updateDialogPosition()
				val ui = getModularUI()
				if (ui == null) return
				val anchor = localToWorld(Vector2f(getPositionX(), getPositionY()))
				val height = minOf(getCandidates().size, VISIBLE_CHOICES) * CHOICE_HEIGHT + MultiblockLayout.GAP
				if (anchor.y + MultiblockLayout.ROW + height > ui.getScreenHeight() - MultiblockLayout.GAP) {
					val y = ui.ui.rootElement.worldToLocalLayoutOffset(anchor).y
					dialog.layout.top(y - height)
				}
			}
		}
		picker.selectorStyle { it.maxItemCount(VISIBLE_CHOICES).scrollerViewHeight((VISIBLE_CHOICES * CHOICE_HEIGHT + MultiblockLayout.GAP).toFloat()) }
		picker.style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
		picker.dialog.style.backgroundTexture(GuiTextures.BACKGROUND)
		picker.setValue(selected, false)
		picker.setCandidateUIProvider(
			UIElementProvider { value: T ->
				val text = label.apply(value)
				val row = GTLabelElement(text)
				row.layout.widthPercent(100f).height(CHOICE_HEIGHT.toFloat()).paddingHorizontal(2f)
				row.textStyle(
					Consumer { style: TextElement.TextStyle ->
						style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8f)
							.textColor(ink()).textShadow(false).textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE)
					},
				)
				row.style.tooltips(text)
				row
			},
		)
		if (values.size > PAGE) {
			// LDLib creates one widget tree per candidate. Bound that work for large block palettes.
			picker.showPage(0)
			line(
				caption,
				action(0, 0, MultiblockLayout.ROW, Component.literal("<"), Runnable { picker.showPage(-1) }),
				picker,
				action(0, 0, MultiblockLayout.ROW, Component.literal(">"), Runnable { picker.showPage(1) }),
			)
		} else {
			picker.setCandidates(values)
			line(caption, picker)
		}
		return picker
	}

	companion object {
		@field:Trans(source = "+ New rule", translations = [Translation(MinecraftLocale.ZH_CN, "+ 新建规则")])
		private const val NEW = "new"

		@field:Trans(source = "Rule", translations = [Translation(MinecraftLocale.ZH_CN, "规则")])
		private const val RULE = "rule"

		@field:Trans(source = "Remove rule", translations = [Translation(MinecraftLocale.ZH_CN, "移除规则")])
		private const val REMOVE = "remove"

		@field:Trans(source = "Enter two integers between %s and %s, in ascending order.", translations = [Translation(MinecraftLocale.ZH_CN, "请输入 %s 到 %s 之间的整数，左值不能大于右值。")])
		private const val RANGE = "range"

		@field:Trans(source = "Minimum", translations = [Translation(MinecraftLocale.ZH_CN, "最小值")])
		private const val MIN = "min"

		@field:Trans(source = "Maximum", translations = [Translation(MinecraftLocale.ZH_CN, "最大值")])
		private const val MAX = "max"

		@field:Trans(source = "Section · W × H × D", translations = [Translation(MinecraftLocale.ZH_CN, "区段 · 宽 × 高 × 深")])
		private const val SECTION = "section"

		@field:Trans(source = "Width · right to left", translations = [Translation(MinecraftLocale.ZH_CN, "宽度 · 从右向左")])
		private const val WIDTH = "width"

		@field:Trans(source = "Height · bottom to top", translations = [Translation(MinecraftLocale.ZH_CN, "高度 · 自下向上")])
		private const val HEIGHT = "height"

		@field:Trans(source = "Depth · back to front", translations = [Translation(MinecraftLocale.ZH_CN, "深度 · 从后向前")])
		private const val DEPTH = "depth"

		@field:Trans(source = "Use width, height, depth, [parameter], integers and + - * / ( ). Division rounds down.", translations = [Translation(MinecraftLocale.ZH_CN, "可用 width、height、depth、[参数名]、整数和 + - * / ( )，除法向下取整。")])
		private const val EXPRESSION_TIP = "expression_tip"

		private const val PAGE = 64
		private const val VISIBLE_CHOICES = 5
		private const val CHOICE_HEIGHT = MultiblockLayout.ROW - 2

		@field:TransVariants(
			keyPrefix = "gtpm.multiblock.editor",
			value = [
				Variant("front", "Front", [Translation(MinecraftLocale.ZH_CN, "前")]),
				Variant("back_dir", "Back", [Translation(MinecraftLocale.ZH_CN, "后")]),
				Variant("up", "Up", [Translation(MinecraftLocale.ZH_CN, "上")]),
				Variant("down", "Down", [Translation(MinecraftLocale.ZH_CN, "下")]),
				Variant("left", "Left", [Translation(MinecraftLocale.ZH_CN, "左")]),
				Variant("right", "Right", [Translation(MinecraftLocale.ZH_CN, "右")]),
			],
		)
		private val DIRECTIONS = ObjectList.of<PatternDirection>(*PatternDirection.values())

		@field:TransVariants(
			keyPrefix = "gtpm.multiblock.editor",
			value = [
				Variant("name", "Rule ID", [Translation(MinecraftLocale.ZH_CN, "规则 ID")]),
				Variant("invalid_name", "Use letters, numbers, dots, underscores or hyphens.", [Translation(MinecraftLocale.ZH_CN, "请用字母、数字、点、下划线或短横线填写 ID。")]),
				Variant("duplicate", "Duplicate rule ID %s", [Translation(MinecraftLocale.ZH_CN, "规则 ID 重复，%s")]),
			],
		)
		private val IDENTIFIER: Pattern = Pattern.compile("[\\p{L}\\p{N}_.-]{1,64}")

		fun identifier(input: GTTextFieldElement): String {
			val id: String = input.getText().trim()
			require(IDENTIFIER.matcher(id).matches()) { tr("invalid_name").string }
			return id
		}

		@field:Trans(source = "Enter an integer between %s and %s.", translations = [Translation(MinecraftLocale.ZH_CN, "请输入 %s 到 %s 之间的整数。")])
		private const val INTEGER = "integer"

		fun integer(input: GTTextFieldElement, min: Int, max: Int): Int {
			try {
				val value = Integer.parseInt(input.getRawText().trim())
				if (value >= min && value <= max) return value
			} catch (failure: NumberFormatException) {
				throw IllegalArgumentException(tr(INTEGER, min, max).string, failure)
			}
			throw IllegalArgumentException(tr(INTEGER, min, max).string)
		}

		fun tr(key: String, vararg args: Any): Component = Component.translatable("gtpm.multiblock.editor." + key, *args)
	}
}
