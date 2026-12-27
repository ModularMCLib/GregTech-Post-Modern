package com.modularmc.gtpm.client.gui.multiblock

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTIntInputElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis.Companion.of
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Constant
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Parameter
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Subtract
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint.Comparison.LESS_OR_EQUAL

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.Reference2IntMap

import java.util.function.BiConsumer
import java.util.function.IntBinaryOperator
import java.util.function.IntConsumer
import java.util.function.IntSupplier
import java.util.function.ObjIntConsumer
import kotlin.math.max

/** A scrollable column. Full-width actions follow the viewport as the scrollbar appears and disappears. */
@TransPrefix(valuePrefix = "gtpm.multiblock.configuration")
class MultiblockOptions : GTScrollerViewElement() {
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("variant", "Variant", [Translation(MinecraftLocale.ZH_CN, "样式")]),
			Variant("variant_index", "Variant %s / %s", [Translation(MinecraftLocale.ZH_CN, "样式 %s / %s")]),
		],
	)
	private val controls = ObjectArrayList<UIElement>()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration.measure",
		value = [
			Variant("left", "Left radius", [Translation(MinecraftLocale.ZH_CN, "左侧距离")]),
			Variant("right", "Right radius", [Translation(MinecraftLocale.ZH_CN, "右侧距离")]),
			Variant("front", "Front radius", [Translation(MinecraftLocale.ZH_CN, "前侧距离")]),
			Variant("back", "Back radius", [Translation(MinecraftLocale.ZH_CN, "后侧距离")]),
			Variant("up", "Ceiling height", [Translation(MinecraftLocale.ZH_CN, "上方距离")]),
			Variant("down", "Floor depth", [Translation(MinecraftLocale.ZH_CN, "下方距离")]),
			Variant("linked", "Adjusts %1\$s only when the difference exceeds %2\$s.", [Translation(MinecraftLocale.ZH_CN, "相差超过 %2\$s 格时，自动调整%1\$s。")]),
		],
	)
	private val inputs = ObjectArrayList<GTIntInputElement>()
	private var width = 0
	private var y = 0

	init {
		layout.paddingAll(MultiblockLayout.GAP.toFloat())
		scrollerStyle {
			it.mode(ScrollerMode.VERTICAL)
				.verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
				.scrollerViewStyle(0f).minScrollPixel(MultiblockLayout.STEP.toFloat())
				.maxScrollPixel(MultiblockLayout.STEP.toFloat())
		}
		viewPort {
			it.layout.paddingAll(0f)
			it.style.backgroundTexture(IGuiTexture.EMPTY)
		}
		verticalScroller { bar ->
			bar.layout.width(SCROLL.toFloat()).marginLeft(SCROLL_GAP.toFloat()).flexShrink(0f).gapRow(0f)
			bar.headButton { it.setDisplay(false) }
			bar.tailButton { it.setDisplay(false) }
			bar.scrollContainer { it.style.backgroundTexture(GuiTextures.SLIDER_BACKGROUND) }
			bar.scrollBar { thumb ->
				thumb.buttonStyle {
					it.baseTexture(GuiTextures.BUTTON).hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON)
				}
			}
		}
	}

	fun begin(panelWidth: Int) {
		clearAllScrollViewChildren()
		controls.clear()
		inputs.clear()
		startRows(panelWidth)
		style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
	}

	/** Reposition existing inputs without losing their values or keyboard focus.  */
	fun startRows(panelWidth: Int) {
		width = panelWidth - 2 * MultiblockLayout.GAP - SCROLL - SCROLL_GAP
		y = 0
	}

	private val contentHeight get() = max(0, y - MultiblockLayout.GAP)

	/** Rebuild trailing labels and icons without detaching a focused parameter above them. */
	internal fun readOnlyTail(draw: () -> Unit): () -> Unit {
		val first = viewContainer.children.size
		val top = y
		draw()
		return {
			val children = viewContainer.children
			for (index in children.lastIndex downTo first) removeScrollViewChild(children[index])
			y = top
			draw()
			viewContainer.layout.height(contentHeight.toFloat())
		}
	}

	fun finish(x: Int, top: Int, height: Int) {
		viewContainer.layout.widthPercent(100f).height(contentHeight.toFloat())
		UITemplate.setBounds(
			this,
			x,
			top,
			width + 2 * MultiblockLayout.GAP + SCROLL + SCROLL_GAP,
			height,
		)
	}

	fun interactive(ready: Boolean) {
		for (control in controls) control.setActive(ready)
	}

	fun hasError(): Boolean = inputs.any { it.hasInvalidInput() }

	fun editing(): Boolean = inputs.any { it.isEditing }

	fun rowWidth(): Int = width

	fun remainingHeight(height: Int): Int = height - y - MultiblockLayout.GAP

	fun nextRow(height: Int): Int {
		val top = y
		y += height + MultiblockLayout.GAP
		return top
	}

	fun caption(value: Component): GTLabelElement {
		val title = MultiblockWidgets.label(0, y, width, value).setFontSize(8f)
		addScrollViewChild(title)
		y += 12
		return title
	}

	fun row(value: Component, click: Runnable): GTButtonElement {
		val button = MultiblockWidgets.action(0, nextRow(MultiblockLayout.ROW), width, value, click)
		button.layout.widthPercent(100f)
		addScrollViewChild(button)
		controls.add(button)
		return button
	}

	fun casings(enabled: Boolean, click: Runnable) {
		toggle(MultiblockWidgets.text(CASINGS), enabled, click).style
			.tooltips(MultiblockWidgets.text(CASINGS_HINT))
	}

	fun toggle(name: Component, enabled: Boolean, click: Runnable): GTButtonElement {
		val control = MultiblockWidgets.lever(0, nextRow(MultiblockLayout.ROW), width, name, enabled, click)
		control.layout.widthPercent(100f)
		addScrollViewChild(control)
		controls.add(control)
		return control
	}

	fun step(value: Component, previous: Runnable, next: Runnable, canGoBack: Boolean, canGoForward: Boolean) {
		val top = nextRow(MultiblockLayout.ROW)
		val name = MultiblockWidgets.label(
			MultiblockLayout.ROW + 2,
			top + 3,
			width - 2 * (MultiblockLayout.ROW + 2),
			value,
		).setFontSize(8f)
			.setTextAlignHorizontal(Horizontal.CENTER)
		addScrollViewChild(name)
		stepButton(0, top, GuiTextures.BUTTON_LEFT, previous, canGoBack, value)
		stepButton(width - MultiblockLayout.ROW, top, GuiTextures.BUTTON_RIGHT, next, canGoForward, value)
	}

	private fun stepButton(x: Int, top: Int, texture: IGuiTexture, move: Runnable, enabled: Boolean, tip: Component) {
		if (!enabled) return
		val button = MultiblockWidgets.action(x, top, MultiblockLayout.ROW, Component.empty(), move)
		MultiblockWidgets.icon(button, texture)
		button.style.tooltips(tip)
		addScrollViewChild(button)
		controls.add(button)
	}

	private fun number(name: Component, value: IntSupplier, min: Int, max: Int, step: IntBinaryOperator, inputWidth: Int = width, hint: Component? = null, inputChanged: IntConsumer) {
		val range = MultiblockWidgets.text(REPEAT_RANGE, min, max).copy()
		if (hint != null) range.append("\n").append(hint)
		val title = if (inputWidth == width) {
			caption(name)
		} else {
			MultiblockWidgets.label(0, y + 3, width - inputWidth - MultiblockLayout.GAP, name).setFontSize(8f).also { addScrollViewChild(it) }
		}
		title.style.tooltips(name, range)
		val input = GTIntInputElement(0, nextRow(MultiblockLayout.ROW), inputWidth, MultiblockLayout.ROW, value, inputChanged)
			.setMin(min).setMax(max).setStepValue(step).useMachineInset().setFieldTooltip(range)
		if (inputWidth != width) input.layout.leftAuto().right(0f)
		inputs.add(input)
		controls.add(input)
		addScrollViewChild(input)
	}

	@TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("axis.depth", "Depth", [Translation(MinecraftLocale.ZH_CN, "深度")]),
			Variant("axis.height", "Height", [Translation(MinecraftLocale.ZH_CN, "高度")]),
			Variant("axis.width", "Width", [Translation(MinecraftLocale.ZH_CN, "宽度")]),
			Variant("dimension", "%s: %s", [Translation(MinecraftLocale.ZH_CN, "%s：%s")]),
			Variant("repeat_axis", "Repeat along %s", [Translation(MinecraftLocale.ZH_CN, "重复方向：%s")]),
		],
	)
	@JvmRecord
	data class Dimension(val index: Int, val axis: PatternAxis)

	/** Resolve steps in repetition space so a two-block section is never stuck between attainable sizes.  */
	fun parameters(pattern: MultiBlockPattern, repetitions: IntArray, choices: Object2ObjectMap<String, String>, pending: Reference2IntMap<PatternAxis>, resize: ObjIntConsumer<Dimension>, measure: BiConsumer<String, String>, choose: BiConsumer<String, String>, editing: Runnable) {
		val axes = pattern.getSourceDefinition().axes
		val sizes = pattern.getDimensions(repetitions, choices)
		for ((val index, val axis, val minimum, val maximum) in pattern.getRepeatDescriptors()) {
			if (minimum == maximum) continue
			val relative = axis.relativeTo(axes)
			val bounds = repetitions.clone()
			fun sizeAt(amount: Int): Int {
				bounds[index] = amount
				return pattern.getDimensions(bounds, choices)[axis.ordinal]
			}
			val min = sizeAt(minimum)
			val max = sizeAt(maximum)
			if (min == max) continue
			val dimension = Dimension(index, relative)
			var current = pending.getOrDefault(relative, sizes[axis.ordinal])
			number(
				MultiblockWidgets.text("axis.${relative.name.lowercase()}"),
				{ current },
				min,
				max,
				{ value, step ->
					val count = pattern.resizeLayout(repetitions, choices, index, value)[index]
					sizeAt(Math.clamp(count.toLong() + step, minimum, maximum))
				},
			) { value ->
				current = value
				resize.accept(dimension, value)
				editing.run()
			}
		}
		measurements(pattern, choices, measure, editing)
		for ([id, path, values] in pattern.getChoiceDescriptors()) {
			val index = values.indexOf(choices.getOrDefault(path, values.first()))
			caption(MultiblockWidgets.text("variant_index", index + 1, values.size)).style.tooltips(Component.literal(id))
			step(
				Component.literal(values[index]),
				{ choose.accept(path, values[index - 1]) },
				{ choose.accept(path, values[index + 1]) },
				canGoBack = index > 0,
				canGoForward = index < values.lastIndex,
			)
		}
		for ([path, descriptor, selection] in pattern.expandLayout(repetitions, choices).moduleChoices) {
			(val id, val kind, val candidates) = descriptor
			val name = Component.literal(id)
			if (kind == PatternModuleDescriptor.Kind.OPTIONAL) {
				val present = selection == "present"
				toggle(name, present) { choose.accept(path, if (present) "absent" else "present") }
				continue
			}
			val index = candidates.indexOf(selection)
			caption(name)
			step(
				Component.literal(selection),
				{ choose.accept(path, candidates[index - 1]) },
				{ choose.accept(path, candidates[index + 1]) },
				canGoBack = index > 0,
				canGoForward = index < candidates.lastIndex,
			)
		}
	}

	private fun measurements(pattern: MultiBlockPattern, choices: Object2ObjectMap<String, String>, measure: BiConsumer<String, String>, editing: Runnable) {
		val measurements = pattern.getMeasurements()
		if (measurements.isEmpty()) return
		val values = pattern.getMeasurementValues(choices)
		val names = measurements.mapTo(ObjectArrayList(measurements.size)) { (val parameter, val direction) ->
			if (parameter == direction.name.lowercase()) MultiblockWidgets.text("measure.$parameter") else Component.literal(parameter)
		}
		val font = Minecraft.getInstance().font
		val labelWidth = names.maxOf { Math.ceilDiv(font.width(it) * 8, font.lineHeight) }
		val available = width - labelWidth - MultiblockLayout.GAP
		val inputWidth = if (available < 56) width else minOf(available, (width / 2).coerceIn(56, 84))
		fun update(parameter: String, value: Int) {
			if (values.put(parameter, value) != value) measure.accept("@measure:$parameter", value.toString())
		}
		for ([index, measurement] in measurements.withIndex()) {
			(val parameter, val min = minimum, val max = maximum) = measurement
			val link = pattern.getSourceDefinition().linkedDistance(index)
			val hint = link?.let { [other, limit] -> MultiblockWidgets.text("measure.linked", names[other], limit) }
			number(names[index], { values.getInt(parameter) }, min, max, { value, step -> Math.clamp(value.toLong() + step, min, max) }, inputWidth, hint) { value ->
				update(parameter, value)
				link?.let { [other, limit] ->
					val opposite = measurements[other].parameter
					val adjusted = values.getInt(opposite).toLong().coerceIn(value.toLong() - limit, value.toLong() + limit)
					update(opposite, adjusted.toInt())
				}
				editing.run()
			}
		}
	}

	/** Only mirrored bounds a - b <= n and b - a <= n make two opposing distances move together. */
	private fun PatternDefinition.linkedDistance(index: Int): Pair<Int, Int>? {
		if (sizeConstraints.isEmpty()) return null
		(val parameter, val direction, val start, val minimum, val maximum) = measurements[index]
		val other = measurements.indices.singleOrNull {
			val candidate = measurements[it]
			candidate.start == start && candidate.direction != direction && of(candidate.direction) == of(direction) &&
				candidate.minimum == minimum && candidate.maximum == maximum
		} ?: return null
		fun limit(a: String, b: String): Int? {
			val difference = Subtract(Parameter(a), Parameter(b))
			return sizeConstraints.firstNotNullOfOrNull { [left, comparison, right] ->
				if (comparison == LESS_OR_EQUAL && left == difference) (right as? Constant)?.value else null
			}
		}
		val opposite = measurements[other].parameter
		val bound = limit(parameter, opposite) ?: return null
		return if (bound >= 0 && bound == limit(opposite, parameter)) other to bound else null
	}

	companion object {
		@field:Trans(source = "No hatches", translations = [Translation(MinecraftLocale.ZH_CN, "无舱室")])
		private const val CASINGS = "casings"

		@field:Trans(source = "Skips hatches. Install required hatches by hand or turn this off before building.", translations = [Translation(MinecraftLocale.ZH_CN, "跳过舱室。请手动补齐所需舱室，或关闭此选项再搭建。")])
		private const val CASINGS_HINT = "casings_hint"

		@field:Trans(source = "Range: %s–%s", translations = [Translation(MinecraftLocale.ZH_CN, "范围：%s–%s")])
		private const val REPEAT_RANGE = "repeat_range"

		private const val SCROLL = 4
		private const val SCROLL_GAP = 2
	}
}
