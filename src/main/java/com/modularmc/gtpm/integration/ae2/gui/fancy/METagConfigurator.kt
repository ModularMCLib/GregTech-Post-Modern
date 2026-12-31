package com.modularmc.gtpm.integration.ae2.gui.fancy

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTIntInputElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.integration.ae2.machine.MEStockingTagInputPartMachine

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button

@TransPrefix(valuePrefix = "gtpm.gui.me_tag")
@VariantEnUS("filter", "Tag filter")
@VariantZhCN("filter", "标签过滤")
@VariantEnUS("allow", "Include")
@VariantZhCN("allow", "允许标签")
@VariantEnUS("deny", "Exclude")
@VariantZhCN("deny", "排除标签")
@VariantEnUS("minimum", "Minimum")
@VariantZhCN("minimum", "最低可用量")
@JvmRecord
data class METagConfigurator(val machine: MEStockingTagInputPartMachine) : IFancyConfigurator {
	override fun getTitle(): Component = text("filter")

	override fun getIcon(state: Button.State): IGuiTexture = GuiTextures.itemStack(GTItems.TAG_FILTER.asStack())

	override fun getConfiguratorHeight(): Int = 102

	override fun createConfigurator(): UIElement = UITemplate.setBounds(UIElement(), 0, 0, getConfiguratorWidth(), getConfiguratorHeight()).apply {
		repeat(2) { i ->
			val exclude = i == 1
			val y = i * 28 + 2
			val title = text(if (exclude) "deny" else "allow")
			addChildren(
				GTLabelElement(4, y, 108, 10, title),
				GTTextFieldElement(4, y + 10, 112, 15).setAnyString().useMachineInset().apply {
					getStyle().tooltips(title)
					setText(if (exclude) machine.excludedTag else machine.allowedTag, false)
					setTextResponder { if (machine.isRemote()) machine.rpcToServer("configureTag", exclude, it) }
				},
			)
		}
		val amountTitle = text("minimum").append(if (machine.isFluid()) " (mB)" else "")
		val period = Component.translatable("gtpm.gui.title.adv_stocking_config.ticks_per_cycle")
		addChildren(
			GTLabelElement(4, 63, 60, 12, amountTitle),
			GTIntInputElement(66, 60, 50, 16, machine::getMinStackSize, machine::setMinStackSize)
				.setMin(1).useMachineInset().setFieldTooltip(amountTitle),
			GTLabelElement(4, 83, 60, 12, period),
			GTIntInputElement(66, 80, 50, 16, machine::getTicksPerCycle, machine::setTicksPerCycle)
				.setMin(1).useMachineInset().setFieldTooltip(period),
		)
	}

	private fun text(key: String) = Component.translatable("gtpm.gui.me_tag.$key")
}
