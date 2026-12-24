package com.modularmc.gtpm.api.machine.fancyconfigurator

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.fancy.IFancyUIProvider
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeModePart
import com.modularmc.gtpm.api.recipe.GTRecipeType
import com.modularmc.gtpm.common.data.GTItems

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

import kotlin.math.max
import kotlin.math.min

/** 配方类型选择页。每个可用类型各占一行，「组合模式／机器模式」放在末尾。*/
@TransVariants(
	keyPrefix = "gtpm.gui.machinemode",
	value = [
		Variant(
			id = "combined",
			source = "Combined / Machine",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "组合模式/机器模式")],
		), Variant(
			id = "type_isolation",
			source = "Restrict this input to the selected recipe type",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "配方类型隔离，仅此部件使用所选类型")],
		),
	],
)
class PartRecipeModePage(private val part: RecipeModePart) : IFancyUIProvider {
	override fun createUIWidget(shell: FancyMachineUIWidget?): UIElement = ModeList()

	private inner class ModeList : UIElement() {
		private var types: Array<GTRecipeType> = emptyArray()
		private var selected: GTRecipeType? = null

		init {
			UITemplate.setBounds(this, 0, 0, this@PartRecipeModePage.getPageWidth(), this@PartRecipeModePage.getPageHeight())
			style { it.backgroundTexture(GuiTextures.BACKGROUND_INVERSE) }
			rebuild()
		}

		private fun rebuild() {
			clearAllChildren()
			types = part.availableModes().clone()
			val rows = types.size + 1
			val height = this@PartRecipeModePage.getPageHeight()
			val row = min(20, (height - 4) / rows)
			val top = (height - row * rows) / 2
			for (i in 0..types.size) {
				val mode = types.getOrNull(i)
				val id = mode?.registryName?.toString().orEmpty()
				addChild(
					object : GTButtonElement(2, top + i * row, 136, row, GuiTextures.BUTTON, { event ->
						val machine = part.self()
						if (machine.isRemote && types.isNotEmpty()) machine.rpcToServer("selectRecipeMode", id)
						event.stopImmediatePropagation()
						event.hasHandler = true
					}) {
						override fun screenTick() {
							setButtonIcon(IGuiTexture.EMPTY, selected === mode)
							super.screenTick()
						}
					}.apply {
						setText(Component.translatable(mode?.translationKey ?: "gtpm.gui.machinemode.combined"))
						if (mode != null) getStyle().tooltips(Component.translatable("gtpm.gui.machinemode.type_isolation"))
					},
				)
			}
		}

		override fun screenTick() {
			if (!types.contentEquals(part.availableModes())) rebuild()
			selected = part.selectedMode()
			super.screenTick()
		}
	}

	override fun getPageWidth(): Int = 140

	override fun getPageHeight(): Int = max(74, (part.availableModes().size + 1) * 20 + 4)

	override fun getTitle(): Component = Component.translatable("gtpm.gui.machinemode.title")

	/**
	 * 沿用机器模式页签的机械臂图标。
	 */
	override fun getTabIcon(): IGuiTexture = GuiTextures.itemStack(GTItems.ROBOT_ARM_LV.get())

	/**
	 * 沿用机器模式页签的悬停提示。
	 */
	override fun getTabTooltips(): List<Component> = listOf(Component.translatable("gtpm.gui.machinemode.tab_tooltip"))
}
