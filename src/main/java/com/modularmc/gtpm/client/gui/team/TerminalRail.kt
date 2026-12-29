package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.box
import com.modularmc.gtpm.api.gui.element.label
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture
import com.modularmc.gtpm.api.gui.texture.ResourceTexture
import com.modularmc.gtpm.common.team.terminal.RecordLabel
import com.modularmc.gtpm.common.team.terminal.TerminalTab
import com.modularmc.gtpm.common.team.terminal.TerminalText

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal

/** Same artwork and 20 px overhang as the machine tabs, without a machine holder. */
internal object TerminalRail {
	const val OVERHANG = 20
	private const val SIZE = 24
	private const val GAP = 2
	private val normal = ResourceTexture(Sprite.SIDE_TAB)
	private val hover = ResourceTexture(Sprite.SIDE_TAB_HOVER)

	// Preserve the two corner pixels of the window highlight. Only the open edge covers the rim.
	private val selected = object : ResourceTexture(Sprite.SIDE_TAB_SELECTED) {
		override fun drawInternal(graphics: GuiGraphics, mouseX: Float, mouseY: Float, x: Float, y: Float, width: Float, height: Float, partialTicks: Float) {
			val u = OVERHANG.toFloat() / SIZE
			drawSubAreaInternal(graphics, x, y, OVERHANG.toFloat(), height, 0f, 0f, u, 1f)
			drawSubAreaInternal(graphics, x + OVERHANG, y + 1, 2f, height - 2, u, 1f / SIZE, 2f / SIZE, 22f / SIZE)
		}
	}

	private val tabs = listOf(TerminalTab.OVERVIEW, TerminalTab.PEOPLE, TerminalTab.TREE, TerminalTab.ROLES, TerminalTab.ASSETS, TerminalTab.APPROVAL, TerminalTab.AUDIT)

	fun attach(root: UIElement, screen: TerminalScreen) {
		val menu = screen.menu
		for (i in 0..tabs.size) {
			val tab = tabs.getOrNull(i)
			val current = if (tab == null) menu.tab !in tabs else menu.tab == tab
			val y = 8 + i * (SIZE + GAP)
			val button = GTButtonElement(0, y, SIZE, SIZE)
			button.noText()
			button.setButtonTextures(if (current) selected else normal, if (current) selected else hover, selected)
			button.setIcon(pageIcon(tab.orEmpty()).copy().transform(-1, 0))
			button.style.tooltips(tab?.let(TerminalTab::label) ?: TerminalText.MENU())
			button.setId("team_tab_${tab ?: "more"}")
			button.setOnClick {
				if (tab == null) {
					screen.allPages()
				} else if (!current) {
					screen.navigate("tab", tab)
				}
			}
			root.addChild(button)
			if (tab == TerminalTab.APPROVAL && menu.pending > 0) {
				val badge = button.box(0, 1, 8, 8, ColorRectTexture(0xFF853725.toInt()))
				badge.label(0, 0, 8, 8, Component.literal(if (menu.pending > 9) "9+" else menu.pending.toString()), -1, 6, Horizontal.CENTER)
				badge.style.tooltips(RecordLabel.PENDING(menu.pending))
			}
		}
	}
}
