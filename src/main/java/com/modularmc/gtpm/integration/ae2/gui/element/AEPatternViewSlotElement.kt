package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement

import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.neoforge.items.IItemHandlerModifiable

import appeng.api.crafting.PatternDetailsHelper
import appeng.api.stacks.AEItemKey
import appeng.crafting.pattern.EncodedPatternItem
import appeng.items.misc.WrappedGenericStack
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext

import java.util.function.BooleanSupplier

/**
 * Item-handler slot that keeps an encoded AE2 pattern as its value while rendering the pattern's primary output.
 */
class AEPatternViewSlotElement @JvmOverloads constructor(patternInventory: IItemHandlerModifiable, slotIndex: Int, private val level: Level, changeListener: Runnable, openingValid: BooleanSupplier = BooleanSupplier { true }) : GTItemSlotElement(patternInventory, slotIndex) {
	init {
		setCanPlace { stack -> openingValid.asBoolean && stack.item is EncodedPatternItem<*> }
		setCanTake { openingValid.asBoolean }
		setChangeListener(changeListener)
		setBackgroundTexture(GuiTextures.SLOT)
	}

	override fun drawBackgroundTexture(context: GUIContext) {
		super.drawBackgroundTexture(context)
		if (!getSlot().hasItem()) {
			context.drawTexture(
				GuiTextures.PATTERN_OVERLAY,
				getPositionX(),
				getPositionY(),
				getSizeWidth(),
				getSizeHeight(),
			)
		}
	}

	/** Returns the rendered stack without replacing the encoded pattern in the slot. */
	val displayStack: ItemStack
		get() = displayStack(getValue())

	override fun drawItemStack(guiContext: GUIContext, itemStack: ItemStack) {
		super.drawItemStack(guiContext, displayStack(itemStack))
	}

	private fun displayStack(pattern: ItemStack): ItemStack {
		val encodedPattern = pattern.item as? EncodedPatternItem<*> ?: return pattern
		if (level.isClientSide()) {
			val output: ItemStack = encodedPattern.getOutput(pattern)
			return if (output.isEmpty()) pattern else output
		}
		val details = PatternDetailsHelper.decodePattern(pattern, level)
		if (details == null) {
			return pattern
		}
		val key = details.primaryOutput.what()
		return if (key is AEItemKey) key.toStack() else WrappedGenericStack.wrap(key, 0)
	}
}
