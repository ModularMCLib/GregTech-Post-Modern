package com.modularmc.gtpm.integration.ae2.gui.fancy

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTIntInputElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.integration.ae2.machine.METagInputPartMachine
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import net.minecraft.network.chat.Component

@TransVariants(
    keyPrefix = "gtpm.gui.me_tag",
    value = [Variant(
        id = "filter",
        source = "Tag filter",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "标签过滤")]
    ), Variant(
        id = "allow",
        source = "Include",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "允许标签")]
    ), Variant(
        id = "deny",
        source = "Exclude",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "排除标签")]
    ), Variant(
        id = "target",
        source = "Target",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "每种保有量")]
    ), Variant(
        id = "minimum",
        source = "Minimum",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最低可用量")]
    )]
)
@JvmRecord
data class METagConfigurator(val machine: METagInputPartMachine) : IFancyConfigurator {
	override fun getTitle(): Component = text("filter")

	override fun getIcon(state: Button.State): IGuiTexture = GuiTextures.itemStack(GTItems.TAG_FILTER.asStack())

	override fun getConfiguratorHeight(): Int = if (machine.isStocking()) 102 else 82

	override fun createConfigurator(): UIElement = UITemplate.setBounds(UIElement(), 0, 0, getConfiguratorWidth(), getConfiguratorHeight()).apply {
		repeat(2) { i ->
			val exclude = i == 1
			val y = i * 28 + 2
			val title = text(if (exclude) "deny" else "allow")
			addChildren(
				GTLabelElement(4, y, 108, 10, title),
				GTTextFieldElement(4, y + 10, 112, 15).setAnyString().useMachineInset().apply {
					getStyle().tooltips(title)
					setText(if (exclude) machine.getExcludedTag() else machine.getAllowedTag(), false)
					setTextResponder { if (machine.isRemote()) machine.rpcToServer("configureTag", exclude, it) }
				},
			)
		}
		val stocking = machine.isStocking()
		val amountTitle = text(if (stocking) "minimum" else "target").append(if (machine.isFluid()) " (mB)" else "")
		val amount = if (stocking) GTIntInputElement(66, 60, 50, 16, machine::getMinStackSize, machine::setMinStackSize)
		else GTIntInputElement(66, 60, 50, 16, machine::getTarget, machine::setTarget)
		addChildren(GTLabelElement(4, 63, 60, 12, amountTitle), amount.setMin(1).useMachineInset().setFieldTooltip(amountTitle))
		if (stocking) {
			val period = Component.translatable("gtpm.gui.title.adv_stocking_config.ticks_per_cycle")
			addChildren(
				GTLabelElement(4, 83, 60, 12, period),
				GTIntInputElement(66, 80, 50, 16, machine::getTicksPerCycle, machine::setTicksPerCycle)
					.setMin(1).useMachineInset().setFieldTooltip(period),
			)
		}
	}

	private fun text(key: String) = Component.translatable("gtpm.gui.me_tag.$key")
}
