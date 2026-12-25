package com.modularmc.gtpm.client.gui.multiblock

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.style.BasicStyle
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis.Companion.of
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.Reference2IntMap
import net.minecraft.network.chat.Component
import java.util.function.*
import kotlin.math.max

/** A scrollable column. All rows use the same insets, independent of the scrollbar's visibility.  */
class MultiblockOptions : GTScrollerViewElement() {
    private val controls: ObjectList<UIElement> = ObjectArrayList<UIElement>()
    private val inputs: ObjectList<GTTextFieldElement> = ObjectArrayList<GTTextFieldElement>()
    private var width = 0
    private var y = 0

    init {
        getLayout().paddingAll(MultiblockLayout.GAP.toFloat())
        scrollerStyle(Consumer { style: ScrollerViewStyle ->
            style.mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0f).minScrollPixel(MultiblockLayout.STEP.toFloat())
                .maxScrollPixel(MultiblockLayout.STEP.toFloat())
        })
        viewPort(Consumer { port: UIElement ->
            port.getLayout().paddingAll(0f)
            port.getStyle().backgroundTexture(IGuiTexture.EMPTY)
        })
        verticalScroller(Consumer { bar: Scroller ->
            bar.getLayout().width(SCROLL.toFloat()).gapRow(0f)
            bar.headButton(Consumer { button: Button -> button.setDisplay(false) })
            bar.tailButton(Consumer { button: Button -> button.setDisplay(false) })
            bar.scrollContainer(Consumer { track: UIElement ->
                track.style(Consumer { style: BasicStyle ->
                    style.backgroundTexture(
                        GuiTextures.SLIDER_BACKGROUND
                    )
                })
            })
            bar.scrollBar(Consumer { thumb: Button ->
                thumb.buttonStyle(Consumer { style: Button.ButtonStyle ->
                    style.baseTexture(GuiTextures.BUTTON)
                        .hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON)
                })
            })
        })
    }

    fun begin(panelWidth: Int) {
        clearAllScrollViewChildren()
        controls.clear()
        inputs.clear()
        startRows(panelWidth)
        getStyle().backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
    }

    /** Reposition existing inputs without losing their values or keyboard focus.  */
    fun startRows(panelWidth: Int) {
        width = panelWidth - 2 * MultiblockLayout.GAP - SCROLL - 2
        y = 0
    }

    fun finish(x: Int, top: Int, height: Int) {
        val contentHeight = max(0, y - MultiblockLayout.GAP)
        viewContainer.getLayout().width(width.toFloat()).height(contentHeight.toFloat())
        UITemplate.setBounds<MultiblockOptions>(
            this,
            x,
            top,
            width + 2 * MultiblockLayout.GAP + SCROLL + 2,
            height
        )
    }

    fun interactive(ready: Boolean) {
        controls.forEach(Consumer { element: UIElement -> element.setActive(ready) })
    }

    fun hasError(): Boolean {
        return inputs.stream().anyMatch { obj: GTTextFieldElement -> obj.isError() }
    }

    fun editing(): Boolean {
        return inputs.stream().anyMatch { obj: GTTextFieldElement -> obj.isFocused() }
    }

    fun rowWidth(): Int {
        return width
    }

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
        addScrollViewChild(button)
        controls.add(button)
        return button
    }

    fun casings(enabled: Boolean, click: Runnable) {
        toggle(MultiblockWidgets.text("casings"), enabled, click).getStyle()
            .tooltips(MultiblockWidgets.text("casings_hint"))
    }

    fun toggle(name: Component, enabled: Boolean, click: Runnable): GTButtonElement {
        val control = MultiblockWidgets.lever(0, nextRow(MultiblockLayout.ROW), width, name, enabled, click)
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
            value
        ).setFontSize(8f)
            .setTextAlignHorizontal(Horizontal.CENTER)
        addScrollViewChild(name)
        stepButton(
            0, top, GuiTextures.BUTTON_LEFT, previous, canGoBack,
            value
        )
        stepButton(
            width - MultiblockLayout.ROW, top, GuiTextures.BUTTON_RIGHT, next,
            canGoForward, value
        )
    }

    private fun stepButton(x: Int, top: Int, texture: IGuiTexture, move: Runnable, enabled: Boolean, tip: Component) {
        if (!enabled) return
        val button = MultiblockWidgets.action(x, top, MultiblockLayout.ROW, Component.empty(), move)
        if (texture === GuiTextures.BUTTON_INT_CIRCUIT_MINUS) button.setText("-", false)
        else if (texture === GuiTextures.BUTTON_INT_CIRCUIT_PLUS) button.setText("+", false)
        else MultiblockWidgets.icon(button, texture)
        button.getStyle().tooltips(tip)
        addScrollViewChild(button)
        controls.add(button)
    }

    private fun number(
        name: Component, value: Int, min: Int, max: Int, decrement: IntUnaryOperator,
        increment: IntUnaryOperator, inputChanged: IntConsumer, editing: Runnable
    ) {
        val range = MultiblockWidgets.text("repeat_range", min, max)
        caption(name).getStyle().tooltips(name, range)
        val top = nextRow(MultiblockLayout.ROW)

        class NumberInput : GTTextFieldElement(
            MultiblockLayout.ROW + 2,
            top,
            width - 2 * (MultiblockLayout.ROW + 2),
            MultiblockLayout.ROW
        ) {
            override fun onRawTextUpdate() {
                super.onRawTextUpdate()
                editing.run()
            }

            fun move(step: IntUnaryOperator) {
                if (!isActive() || isError()) return
                val current = getText().toInt()
                val result = step.applyAsInt(current)
                if (current != result) setRawText(result.toString())
            }

            override fun onMouseWheel(event: UIEvent) {
                if (isFocused() && isEditable() && event.deltaY != 0f) {
                    move(if (event.deltaY > 0) increment else decrement)
                    event.stopPropagation()
                }
            }
        }

        val input = NumberInput()
        input.setNumbersOnlyInt(min, max)
        input.setText(value.toString(), false)
        input.setTextResponder(Consumer { raw: String -> inputChanged.accept(raw.toInt()) })
        MultiblockWidgets.styleInput(input)
        input.getStyle().tooltips(name, range)
        inputs.add(input)
        controls.add(input)
        addScrollViewChild(input)
        stepButton(0, top, GuiTextures.BUTTON_INT_CIRCUIT_MINUS, Runnable { input.move(decrement) }, true, range)
        stepButton(
            width - MultiblockLayout.ROW,
            top,
            GuiTextures.BUTTON_INT_CIRCUIT_PLUS,
            Runnable { input.move(increment) },
            true,
            range
        )
    }

    @JvmRecord
    data class Dimension(val index: Int, val axis: PatternAxis)

    /** Resolve steps in repetition space so a two-block section is never stuck between attainable sizes.  */
    fun parameters(
        pattern: MultiBlockPattern, repetitions: IntArray, choices: Object2ObjectMap<String, String>,
        pending: Reference2IntMap<PatternAxis>, resize: ObjIntConsumer<Dimension>,
        choose: BiConsumer<String, String>, editing: Runnable
    ) {
        val axes = pattern.getSourceDefinition().axes
        val sizes = pattern.getDimensions(repetitions, choices)
        for (repeat in pattern.getRepeatDescriptors()) {
            if (repeat.minimum == repeat.maximum) continue
            val index = repeat.index
            val ordinal = repeat.axis.ordinal
            val axis = of(
                when (repeat.axis) {
                    PatternAxis.DEPTH -> axes.depth
                    PatternAxis.HEIGHT -> axes.height
                    PatternAxis.WIDTH -> axes.width
                }
            )
            val bounds = repetitions.clone()
            val sizeAt = IntUnaryOperator { amount: Int ->
                bounds[index] = amount
                pattern.getDimensions(bounds, choices)[ordinal]
            }
            val min = sizeAt.applyAsInt(repeat.minimum)
            val max = sizeAt.applyAsInt(repeat.maximum)
            if (min == max) continue
            val dimension = Dimension(index, axis)
            val count =
                IntUnaryOperator { value: Int -> pattern.resizeLayout(repetitions, choices, index, value)[index] }
            number(
                MultiblockWidgets.text("axis." + axis.name.lowercase()),
                pending.getOrDefault(axis, sizes[ordinal]),
                min,
                max,
                IntUnaryOperator { value: Int -> sizeAt.applyAsInt(max(repeat.minimum, count.applyAsInt(value) - 1)) },
                IntUnaryOperator { value: Int ->
                    sizeAt.applyAsInt(
                        Math.clamp(
                            count.applyAsInt(value).toLong() + 1,
                            repeat.minimum, repeat.maximum
                        )
                    )
                },
                IntConsumer { value: Int -> resize.accept(dimension, value) },
                editing
            )
        }
        val measurements = pattern.getMeasurementValues(choices)
        for (measurement in pattern.getMeasurements()) {
            val parameter = measurement.parameter
            val value = measurements.getInt(parameter)
            val min = measurement.minimum
            val max = measurement.maximum
            val title =
                if (parameter == measurement.direction.name.lowercase()) MultiblockWidgets.text("measure." + parameter) else Component.literal(
                    parameter
                )
            val range = MultiblockWidgets.text("repeat_range", min, max)
            val top = nextRow(MultiblockLayout.ROW)
            val split = width - 54
            val name = MultiblockWidgets.label(0, top + 3, split - 2, title).setFontSize(8f)
            name.getStyle().tooltips(title, range)
            val number = MultiblockWidgets.label(
                split + MultiblockLayout.ROW,
                top + 3,
                22,
                Component.literal(value.toString())
            )
                .setFontSize(8f)
                .setTextAlignHorizontal(Horizontal.CENTER)
            number.getStyle().tooltips(title, range)
            addScrollViewChildren(name, number)
            stepButton(
                split, top, GuiTextures.BUTTON_INT_CIRCUIT_MINUS,
                Runnable { choose.accept("@measure:" + parameter, (value - 1).toString()) },
                value > min, range
            )
            stepButton(
                width - MultiblockLayout.ROW, top, GuiTextures.BUTTON_INT_CIRCUIT_PLUS,
                Runnable { choose.accept("@measure:" + parameter, (value + 1).toString()) },
                value < max, range
            )
        }
        for (choice in pattern.getChoiceDescriptors()) {
            val values = choice.alternatives
            val index = values.indexOf(choices.getOrDefault(choice.path, values.first()))
            caption(MultiblockWidgets.text("variant_index", index + 1, values.size)).getStyle()
                .tooltips(Component.literal(choice.id))
            step(
                Component.literal(values.get(index)), Runnable { choose.accept(choice.path, values.get(index - 1)) },
                Runnable { choose.accept(choice.path, values.get(index + 1)) }, index > 0, index + 1 < values.size
            )
        }
        for (instance in pattern.expandLayout(repetitions, choices).moduleChoices) {
            val descriptor = instance.descriptor
            val name = Component.literal(descriptor.id)
            if (descriptor.kind == PatternModuleDescriptor.Kind.OPTIONAL) {
                val present = instance.selection == "present"
                toggle(name, present, Runnable { choose.accept(instance.path, if (present) "absent" else "present") })
                continue
            }
            val candidates = descriptor.candidates
            val index = candidates.indexOf(instance.selection)
            caption(name)
            step(
                Component.literal(instance.selection),
                Runnable { choose.accept(instance.path, candidates.get(index - 1)) },
                Runnable { choose.accept(instance.path, candidates.get(index + 1)) }, index > 0,
                index + 1 < candidates.size
            )
        }
    }

    companion object {
        private const val SCROLL = 4
    }
}
