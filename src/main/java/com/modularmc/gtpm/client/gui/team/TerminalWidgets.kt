package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.GTValues.HV
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.head
import com.modularmc.gtpm.api.gui.element.image
import com.modularmc.gtpm.api.gui.element.portrait
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.api.gui.texture.ResourceTexture
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.data.GTMachines
import com.modularmc.gtpm.common.team.terminal.Row
import com.modularmc.gtpm.common.team.terminal.RowType
import com.modularmc.gtpm.common.team.terminal.TerminalTab
import com.modularmc.gtpm.common.team.terminal.TerminalText
import com.modularmc.gtpm.common.team.uuidOrNull

import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Items

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

internal fun scrollRange(first: Int, visible: Int, count: Int) = TerminalText.SCROLL(first + 1, minOf(count, first + visible), count)

internal fun pageIcon(tab: String): IGuiTexture = when (tab) {
	TerminalTab.TEAMS -> GuiTextures.GREGTECH_LOGO
	TerminalTab.PEOPLE -> portrait(Minecraft.getInstance().user.profileId)
	TerminalTab.TREE -> ResourceTexture("gtpm:textures/item/hv_conveyor_module.png")
	TerminalTab.ROLES -> GuiTextures.BUTTON_LOCK
	TerminalTab.ASSETS -> ItemStackTexture(GTMachines.ELECTRIC_FURNACE[HV].asStack())
	TerminalTab.APPROVAL -> GuiTextures.buttonState(GuiTextures.BUTTON_STRUCTURE_CHECK, false)
	TerminalTab.AUDIT -> ItemStackTexture(GTItems.PORTABLE_SCANNER.asStack())
	TerminalTab.EXTERNAL -> ItemStackTexture(GTItems.TOOL_DATA_STICK.asStack())
	TerminalTab.ARCHIVE -> ItemStackTexture(Items.CHEST)
	TerminalTab.RELATIONS -> ItemStackTexture(GTItems.FIELD_GENERATOR_EV.asStack())
	TerminalTab.RESEARCH -> ResourceTexture("gtpm:textures/item/quantum_processor.png")
	TerminalTab.OVERVIEW -> ItemStackTexture(GTItems.TERMINAL.asStack())
	else -> ResourceTexture("gtpm:textures/item/advanced_integrated_circuit.png")
}

internal fun UIElement.rowIcon(row: Row, tab: String, x: Int, y: Int, size: Int) {
	if (row.type == RowType.MEMBER || row.type == RowType.INVITATION) {
		row.icon.uuidOrNull()?.let {
			head(x, y, size, it)
			return
		}
	}
	val texture = when (row.type) {
		RowType.OFFER, RowType.MACHINE -> machineIcon(row.icon)

		RowType.LINK -> pageIcon(row.key)

		RowType.REQUEST -> when (row.icon) {
			"offer", "archive", "dispose" -> pageIcon(TerminalTab.ASSETS)
			"grant", "appoint", "role" -> pageIcon(TerminalTab.ROLES)
			"research" -> pageIcon(TerminalTab.RESEARCH)
			else -> pageIcon(tab)
		}

		else -> pageIcon(tab)
	}
	image(x, y, size, size, texture)
}

internal fun machineIcon(description: String): IGuiTexture {
	val path = description.removePrefix("block.").replaceFirst('.', ':')
	val item = ResourceLocation.tryParse(path)?.let { BuiltInRegistries.ITEM.get(it) }
	return if (item == null || item == Items.AIR) pageIcon(TerminalTab.ASSETS) else ItemStackTexture(item)
}
