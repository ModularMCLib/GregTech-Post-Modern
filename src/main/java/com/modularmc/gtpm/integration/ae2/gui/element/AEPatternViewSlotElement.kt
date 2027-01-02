package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement

import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource

import appeng.api.crafting.PatternDetailsHelper
import appeng.api.stacks.AEItemKey
import appeng.crafting.pattern.EncodedPatternItem
import appeng.items.misc.WrappedGenericStack
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext

import java.util.function.BooleanSupplier

/**
 * 槽内保留编码后的 AE2 样板，绘制时显示样板的主产物。
 */
class AEPatternViewSlotElement @JvmOverloads constructor(patternInventory: ResourceHandler<ItemResource>, slotIndex: Int, private val level: Level, changeListener: Runnable, openingValid: BooleanSupplier = BooleanSupplier { true }) : GTItemSlotElement(patternInventory, slotIndex) {
	init {
		setCanPlace { stack -> openingValid.asBoolean && stack.item is EncodedPatternItem<*> }
		setCanTake { openingValid.asBoolean }
		setChangeListener(changeListener)
		setBackgroundTexture(GuiTextures.SLOT)
		slotStyle { it.slotOverlay(GuiTextures.PATTERN_OVERLAY).showSlotOverlayOnlyEmpty(true) }
	}

	/** 返回用于绘制的堆叠，保留槽里原有的编码样板。 */
	val displayStack: ItemStack
		get() = displayStack(getValue())

	override fun drawItemStack(guiContext: IGUIContext, itemStack: ItemStack) {
		super.drawItemStack(guiContext, displayStack(itemStack))
	}

	private fun displayStack(pattern: ItemStack): ItemStack {
		val encodedPattern = pattern.item as? EncodedPatternItem<*> ?: return pattern
		if (level.isClientSide()) {
			val output: ItemStack = encodedPattern.getOutput(pattern)
			return if (output.isEmpty()) pattern else output
		}
		val details = PatternDetailsHelper.decodePattern(pattern, level) ?: return pattern
		val key = details.primaryOutput.what()
		return if (key is AEItemKey) key.toStack() else WrappedGenericStack.wrap(key, 0)
	}
}
