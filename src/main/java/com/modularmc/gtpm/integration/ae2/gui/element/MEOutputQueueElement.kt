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
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualItemHeightMode
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualScrollerView
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext

import kotlin.math.roundToInt

/** 用原有的槽位和数量底板显示统一的 ME 发送队列，空行仅参与绘制。 */
internal class MEOutputQueueElement(private val buffer: KeyStorage) : VirtualScrollerView<KeyStorage.Entry>() {
	private var displayed = buffer.entries

	init {
		UITemplate.setBounds(this, INSET, TOP, ROW_WIDTH, QUEUE_HEIGHT)
		GTScrollerViewElement.scrollByRow(this, ROW_HEIGHT)
		scrollerStyle { it.adaptiveWidth(false).adaptiveHeight(false) }
		virtualScrollerViewStyle {
			it.itemHeightMode(VirtualItemHeightMode.FIXED).estimatedItemHeight(ROW_HEIGHT.toFloat()).overscanPixels(ROW_HEIGHT.toFloat())
		}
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
		context.drawTexture(GuiTextures.SLOT_GRID, x, y, ROW_WIDTH.toFloat(), QUEUE_HEIGHT.toFloat())
		for (row in 0..<VISIBLE_ROWS) {
			val height = if (row == VISIBLE_ROWS - 1) ROW_HEIGHT - 2 else ROW_HEIGHT - 1
			context.drawTexture(amountFace, x + ROW_HEIGHT + 1, y + row * ROW_HEIGHT + 1, AMOUNT_WIDTH - 2f, height.toFloat())
		}
	}

	private fun createRow(entry: KeyStorage.Entry): UIElement = UITemplate.setBounds(UIElement(), 0, 0, ROW_WIDTH, ROW_HEIGHT).apply {
		val key = entry.key
		val amount = String.format("%,d", entry.amount)
		val tooltipAmount = if (key is AEFluidKey) "$amount mB" else amount
		val icon = object : GTImageElement(0, 0, ROW_HEIGHT, ROW_HEIGHT, IGuiTexture.EMPTY) {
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
			GTLabelElement(ROW_HEIGHT + 3, 0, AMOUNT_WIDTH - 6, ROW_HEIGHT, Component.literal("x$amount")).apply {
				setTextColor(-1).setTextShadow(true).setTextAlignHorizontal(Horizontal.LEFT).setTextAlignVertical(Vertical.CENTER)
				setAllowHitTest(false)
			},
		)
	}

	companion object {
		private val amountFace = GuiTextures.NUMBER_BACKGROUND.getSubTexture(1f / 60, 1f / 16, 58f / 60, 14f / 16)
		const val INSET = 4
		private const val TOP = INSET + 20
		private const val ROW_HEIGHT = 18
		private const val VISIBLE_ROWS = 6
		private const val QUEUE_HEIGHT = ROW_HEIGHT * VISIBLE_ROWS
		const val ROW_WIDTH = 9 * ROW_HEIGHT
		private const val AMOUNT_WIDTH = ROW_WIDTH - ROW_HEIGHT
		const val PAGE_HEIGHT = TOP + QUEUE_HEIGHT + INSET
	}
}
