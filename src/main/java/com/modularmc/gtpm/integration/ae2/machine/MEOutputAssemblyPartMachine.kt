package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTIntInputElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.common.data.GTItems

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button

@field:Trans(
	source = "Output priority",
	translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "输出优先级")],
)
private const val OUTPUT_PRIORITY_KEY = "gtpm.gui.me_pattern.output_priority"

class MEOutputAssemblyPartMachine(info: BlockEntityCreationInfo) : MEOutputPartMachine(info, true, true) {
	@SaveField
	@SyncBoth
	private var priority = 10000

	override fun outputPriority(): Int = priority

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		shell.attachCornerConfigurator(
			this,
			object : IFancyConfigurator {
				override fun getTitle(): Component = Component.translatable(OUTPUT_PRIORITY_KEY)

				override fun getIcon(state: Button.State): IGuiTexture = GuiTextures.itemStack(GTItems.TOOL_DATA_STICK.asStack())

				override fun getConfiguratorHeight(): Int = 25

				override fun createConfigurator(): UIElement = UITemplate.setBounds(UIElement(), 0, 0, getConfiguratorWidth(), getConfiguratorHeight()).apply {
					addChild(
						GTIntInputElement(4, 4, 112, 17, { priority }) { priority = it }
							.setMin(Int.MIN_VALUE + 1).useMachineInset().setFieldTooltip(getTitle()),
					)
				}
			},
		)
		return super.createUIWidget(shell)
	}
}
