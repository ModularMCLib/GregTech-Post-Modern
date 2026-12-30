@file:JvmName("MachineWidgets")

package com.modularmc.gtpm.api.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.texture.IGuiTexture

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents

import java.util.function.Consumer

/** Add the standard text field and a separate confirmation button. Menu data may arrive after the first frame. */
internal fun UIElement.addConfirmedInput(x: Int, y: Int, width: Int, size: Int, tooltip: String, source: () -> String, normalize: (String) -> String, submit: Consumer<String>) {
	var displayed = source()
	val field = GTTextFieldElement(x, y, width - size - 2, size).setAnyString().useMachineInset()
	field.layout.paddingHorizontal(4f).paddingTop((size - 9) / 2f)
	field.textFieldStyle { it.fontSize(9f) }
	field.style.tooltips(tooltip)
	field.setText(displayed, false)
	field.addEventListener(UIEvents.TICK) {
		val value = source()
		// Unrelated menu updates must leave an unfinished edit intact.
		if (value != displayed) {
			displayed = value
			field.setText(value, false)
		}
	}
	val confirm = GTButtonElement(x + width - size, y, size, size).setButtonIcon(GuiTextures.BUTTON_CHECK, false).noText()
	confirm.setOnClick {
		val value = normalize(field.rawText)
		field.setText(value, false)
		submit.accept(value)
	}
	addChildren(field, confirm)
}

/** Scroll a fixed-height row at a time, without placing a scrollbar over the content. */
@JvmOverloads
internal fun GTScrollerViewElement.scrollByRow(step: Int, mode: ScrollerMode = ScrollerMode.VERTICAL, background: IGuiTexture = IGuiTexture.EMPTY) {
	scrollerStyle {
		it.mode(mode).verticalScrollDisplay(ScrollDisplay.NEVER).horizontalScrollDisplay(ScrollDisplay.NEVER)
			.scrollerViewStyle(0f).minScrollPixel(step.toFloat()).maxScrollPixel(step.toFloat())
	}
	viewPort.layout.paddingAll(if (background === IGuiTexture.EMPTY) 0f else 1f)
	viewPort.style.backgroundTexture(background)
	viewPort.addEventListener(UIEvents.MOUSE_WHEEL) { it.hasHandler = true }
}
