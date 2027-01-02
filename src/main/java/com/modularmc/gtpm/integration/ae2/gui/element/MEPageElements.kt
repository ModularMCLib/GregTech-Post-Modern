package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement

import net.minecraft.network.chat.Component
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemUtil

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import org.lwjgl.glfw.GLFW

internal inline fun <T : UIElement> UIElement.place(element: T, x: Int, y: Int, width: Int, height: Int, configure: T.() -> Unit = {}): T = UITemplate.setBounds(element, x, y, width, height).apply(configure).also { addChild(it) }

internal fun UIEvent.consume() {
	stopImmediatePropagation()
	hasHandler = true
}

internal fun UIElement.catalystSlots(items: ResourceHandler<ItemResource>, tanks: Array<out ResourceHandler<FluidResource>>, itemX: Int, fluidX: Int, y: Int, click: (index: Int, fluid: Boolean, shift: Boolean) -> Unit) {
	val itemHint = MEPatternSlotEditor.label("item_hint")
	val fluidHint = Component.translatable("gtpm.fluid.click_combined")
	repeat(9) { index ->
		val dx = index % 3 * 18
		val top = y + index / 3 * 18
		place(GTItemSlotElement(), itemX + dx, top, 18, 18) {
			setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
			getStyle().tooltips(itemHint)
			addEventListener(UIEvents.TICK) { setItem(ItemUtil.getStack(items, index), false) }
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
