package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement

import net.minecraft.network.chat.Component
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.items.IItemHandler

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import org.lwjgl.glfw.GLFW

import kotlin.math.roundToInt

internal const val SLOT_SIZE = 18

internal inline fun <T : UIElement> UIElement.place(element: T, x: Int, y: Int, width: Int, height: Int, configure: T.() -> Unit = {}): T = UITemplate.setBounds(element, x, y, width, height).apply(configure).also { addChild(it) }

/** 保留标题和内边距，只收起完整的槽位行。 */
internal fun fitSlotRows(pageHeight: Int, availableHeight: Int): Int = pageHeight - Math.ceilDiv((pageHeight - availableHeight).coerceAtLeast(0), SLOT_SIZE) * SLOT_SIZE

/** LDLib2 按比例保留滚动位置。缩放窗口或队列增减时重新对齐到整行。 */
internal fun ScrollerView.fitSlotViewport(bottom: Int) {
	getLayout().heightAuto().bottom(bottom.toFloat())
	val align = UIEventListener {
		val rows = ((getContainerHeight() - viewPort.getContentHeight()) / SLOT_SIZE).roundToInt()
		val position = verticalScroller.getNormalizedValue()
		verticalScroller.setNormalizedValue(if (rows > 0) (position * rows).roundToInt().toFloat() / rows else 0f)
	}
	viewPort.addEventListener(UIEvents.LAYOUT_CHANGED, align)
	viewContainer.addEventListener(UIEvents.LAYOUT_CHANGED, align)
}

internal fun UIEvent.consume() {
	stopImmediatePropagation()
	hasHandler = true
}

internal fun UIElement.catalystSlots(items: IItemHandler, tanks: Array<out IFluidHandler>, itemX: Int, fluidX: Int, y: Int, click: (index: Int, fluid: Boolean, shift: Boolean) -> Unit) {
	val itemHint = MEPatternSlotEditor.label("item_hint")
	val fluidHint = Component.translatable("gtpm.fluid.click_combined")
	repeat(9) { index ->
		val dx = index % 3 * 18
		val top = y + index / 3 * 18
		place(GTItemSlotElement(), itemX + dx, top, 18, 18) {
			setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
			getStyle().tooltips(itemHint)
			addEventListener(UIEvents.TICK) { setItem(items.getStackInSlot(index), false) }
			addEventListener(UIEvents.MOUSE_DOWN, { event ->
				if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) click(index, false, event.isShiftDown)
				event.consume()
			}, true)
		}
		place(GTFluidSlotElement(), fluidX + dx, top, 18, 18) {
			setAllowClickFilled(false).setAllowClickDrained(false)
				.setBackgroundTexture(GuiTextures.FLUID_SLOT).setFluidTank(tanks[index], 0)
			getStyle().tooltips(fluidHint)
			addEventListener(UIEvents.MOUSE_DOWN, { event ->
				if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) click(index, true, event.isShiftDown)
				event.consume()
			}, true)
		}
	}
}
