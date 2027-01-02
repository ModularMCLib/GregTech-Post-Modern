package com.modularmc.gtpm.integration.ae2.gui.element

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.integration.ae2.utils.KeyStorage

import com.modularmc.mmclutils.utils.NumberUtils

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.fluids.FluidType

import appeng.client.api.AEKeyRendering
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualItemHeightMode
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualScrollerView
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext
//import com.lowdragmc.lowdraglib2.integration.xei.emi.LDLibEMIPlugin
import com.lowdragmc.lowdraglib2.integration.xei.jei.LDLibJEIPlugin
//import dev.emi.emi.api.neoforge.NeoForgeEmiStack
//import dev.emi.emi.api.stack.EmiStack
//import dev.emi.emi.api.stack.EmiStackInteraction
import mezz.jei.api.constants.VanillaTypes
import mezz.jei.api.neoforge.NeoForgeTypes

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

	override fun drawBackgroundAdditional(context: IGUIContext) {
		super.drawBackgroundAdditional(context)
		val x = viewPort.getContentX()
		val y = viewPort.getContentY()
		context.drawTexture(GuiTextures.SLOT_GRID, x, y, ROW_HEIGHT.toFloat(), QUEUE_HEIGHT.toFloat())
		for (row in 0..<VISIBLE_ROWS) {
			context.drawTexture(GuiTextures.SLOT_DARK, x + ROW_HEIGHT, y + row * ROW_HEIGHT, AMOUNT_WIDTH.toFloat(), ROW_HEIGHT.toFloat())
		}
	}

	private fun createRow(entry: KeyStorage.Entry): UIElement = UITemplate.setBounds(UIElement(), 0, 0, ROW_WIDTH, ROW_HEIGHT).apply {
		val key = entry.key
		val amount = NumberUtils.formatGrouped(entry.amount)
		val tooltipAmount = if (key is AEFluidKey) "$amount mB" else amount
		val displayAmount = if (key is AEFluidKey) tooltipAmount else "x$amount"
		val tooltips = AEKeyRendering.getTooltip(key) + Component.literal(tooltipAmount)
		getStyle().tooltips(*tooltips.toTypedArray())
		// 图标与数量属于同一行。向查看器提供资源本身，避免把整个发送队列的数量写进收藏。
//		if (GTPM.MODS.isEMILoaded()) EmiLookup.bind(this, key)
		if (GTPM.MODS.isJEILoaded()) JeiLookup.bind(this, key)
		val icon = object : GTImageElement(0, 0, ROW_HEIGHT, ROW_HEIGHT, IGuiTexture.EMPTY) {
			override fun drawBackgroundAdditional(context: IGUIContext) {
				super.drawBackgroundAdditional(context)
				if (context is GUIContext) AEKeyRendering.drawInGui(Minecraft.getInstance(), context.graphics, getPositionX().roundToInt() + 1, getPositionY().roundToInt() + 1, key)
			}
		}.setAllowHitTest(false)
		addChildren(
			icon,
			GTLabelElement(ROW_HEIGHT + 3, 0, AMOUNT_WIDTH - 6, ROW_HEIGHT, Component.literal(displayAmount)).apply {
				setTextColor(-1).setTextShadow(true).setTextAlignHorizontal(Horizontal.LEFT).setTextAlignVertical(Vertical.CENTER)
				setAllowHitTest(false)
			},
		)
	}

//	private object EmiLookup {
//		fun bind(row: UIElement, key: AEKey) {
//			LDLibEMIPlugin.stackProvider(row) {
//				val stack = when (key) {
//					is AEItemKey -> EmiStack.of(key.toStack())
//					is AEFluidKey -> NeoForgeEmiStack.of(key.toStack(FluidType.BUCKET_VOLUME))
//					else -> return@stackProvider EmiStackInteraction.EMPTY
//				}
//				EmiStackInteraction(stack, null, false)
//			}
//		}
//	}

	private object JeiLookup {
		fun bind(row: UIElement, key: AEKey) {
			LDLibJEIPlugin.clickableIngredient(row) {
				when (key) {
					is AEItemKey -> LDLibJEIPlugin.createTypedIngredient(VanillaTypes.ITEM_STACK, key.toStack()).orElse(null)
					is AEFluidKey -> LDLibJEIPlugin.createTypedIngredient(NeoForgeTypes.FLUID_STACK, key.toStack(FluidType.BUCKET_VOLUME)).orElse(null)
					else -> null
				}
			}
		}
	}

	companion object {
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
