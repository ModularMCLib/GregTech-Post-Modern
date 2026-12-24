package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.integration.ae2.utils.KeyStorage

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

import appeng.api.client.AEKeyRendering
import appeng.api.stacks.AEFluidKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualItemHeightMode
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualScrollerView
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext

import kotlin.math.roundToInt

/** 用原有的槽位和数量底板显示统一的 ME 发送队列，空行仅参与绘制。 */
internal class MEOutputQueueElement(private val buffer: KeyStorage) : VirtualScrollerView<KeyStorage.Entry>() {
	private var displayed = buffer.entries

	init {
		UITemplate.setBounds(this, 5, TOP, ROW_WIDTH + SCROLLBAR_SPACE, QUEUE_HEIGHT)
		scrollerStyle {
			it.mode(ScrollerMode.VERTICAL).verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
				.adaptiveWidth(false).adaptiveHeight(false).minScrollPixel(ROW_HEIGHT.toFloat()).maxScrollPixel(ROW_HEIGHT.toFloat())
		}
		virtualScrollerViewStyle {
			it.itemHeightMode(VirtualItemHeightMode.FIXED).estimatedItemHeight(ROW_HEIGHT.toFloat()).overscanPixels(ROW_HEIGHT.toFloat())
		}
		viewPort.layout { it.paddingAll(0f) }
		viewPort.style { it.backgroundTexture(IGuiTexture.EMPTY) }
		GTScrollerViewElement.styleCompactVerticalScrollbar(this, Component.translatable("gtpm.gui.me_pattern.scroll"))
		setItemUIProvider(::createRow)
		setItems(displayed)
	}

	override fun screenTick() {
		val current = buffer.entries
		if (current !== displayed) {
			displayed = current
			setItems(current)
		}
		super.screenTick()
	}

	override fun drawBackgroundAdditional(context: GUIContext) {
		super.drawBackgroundAdditional(context)
		val x = viewPort.getContentX()
		val y = viewPort.getContentY()
		for (row in displayed.size..<VISIBLE_ROWS) {
			val rowY = y + row * ROW_HEIGHT
			context.drawTexture(GuiTextures.SLOT, x, rowY, ROW_HEIGHT.toFloat(), ROW_HEIGHT.toFloat())
			context.drawTexture(GuiTextures.NUMBER_BACKGROUND, x + ROW_HEIGHT, rowY, AMOUNT_WIDTH.toFloat(), ROW_HEIGHT.toFloat())
		}
	}

	private fun createRow(entry: KeyStorage.Entry): UIElement = UITemplate.setBounds(UIElement(), 0, 0, ROW_WIDTH, ROW_HEIGHT).apply {
		val key = entry.key
		val amount = String.format("%,d", entry.amount)
		val tooltipAmount = if (key is AEFluidKey) "$amount mB" else amount
		val icon = object : GTImageElement(0, 0, ROW_HEIGHT, ROW_HEIGHT, GuiTextures.SLOT) {
			override fun drawBackgroundAdditional(context: GUIContext) {
				super.drawBackgroundAdditional(context)
				AEKeyRendering.drawInGui(Minecraft.getInstance(), context.graphics, getPositionX().roundToInt() + 1, getPositionY().roundToInt() + 1, key)
			}
		}.apply {
			val tooltips = AEKeyRendering.getTooltip(key).apply { add(Component.literal(tooltipAmount)) }
			getStyle().tooltips(*tooltips.toTypedArray())
		}
		addChildren(
			icon,
			GTImageElement(ROW_HEIGHT, 0, AMOUNT_WIDTH, ROW_HEIGHT, GuiTextures.NUMBER_BACKGROUND).setAllowHitTest(false),
			GTLabelElement(21, 0, 134, ROW_HEIGHT, Component.literal("x$amount")).apply {
				setTextColor(-1).setTextShadow(true).setTextAlignHorizontal(Horizontal.LEFT).setTextAlignVertical(Vertical.CENTER)
				setAllowHitTest(false)
			},
		)
	}

	companion object {
		private const val TOP = 20
		private const val ROW_HEIGHT = 18
		private const val VISIBLE_ROWS = 6
		private const val QUEUE_HEIGHT = ROW_HEIGHT * VISIBLE_ROWS
		private const val AMOUNT_WIDTH = 140
		private const val ROW_WIDTH = ROW_HEIGHT + AMOUNT_WIDTH
		private const val SCROLLBAR_SPACE = 7
		const val PAGE_HEIGHT = TOP + QUEUE_HEIGHT
	}
}
