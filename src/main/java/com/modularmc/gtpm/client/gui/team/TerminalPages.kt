package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.*
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.common.team.Execution
import com.modularmc.gtpm.common.team.TeamText
import com.modularmc.gtpm.common.team.actionLabel
import com.modularmc.gtpm.common.team.terminal.*
import com.modularmc.gtpm.common.team.terminal.TerminalText.*
import com.modularmc.gtpm.common.team.uuidOrNull
import com.modularmc.gtpm.common.team.valueLabel

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents

internal fun UIElement.drawPage(screen: TerminalScreen, w: Int, h: Int) {
	val menu = screen.menu
	val tab = menu.tab
	val actions = menu.choices
	val row = screen.selected
	val assets = tab == TerminalTab.ASSETS
	val approvals = tab == TerminalTab.APPROVAL
	val count = if (approvals) RecordLabel.PENDING(menu.pending) else Component.literal(screen.total.toString())
	val title = TeamText.ITEM(TerminalTab.label(tab), count)
	label(0, 0, w - 135, 17, title, size = 9)
	if (actions.isNotEmpty()) {
		button(w - 65, 0, 65, 17, actionLabel(actions.first()), true) { screen.runAction(actions.first()) }.setId("team_primary")
		if (actions.size > 1) button(w - 129, 0, 61, 17, ACTIONS()) { screen.actionMenu(actions) }.setId("team_actions")
	}
	val side = if (approvals) w * 56 / 100 else (w * 39 / 100).coerceAtLeast(119)
	val left = w - side - 4
	val filters = when (tab) {
		TerminalTab.PEOPLE -> listOf("PRIMARY", "PART_TIME", "online", "invites")
		TerminalTab.ASSETS -> listOf("loaded", "unloaded", "FROZEN")
		TerminalTab.APPROVAL -> listOf("PENDING", "APPROVED", "REJECTED")
		TerminalTab.TEAMS -> listOf("joined", "offers")
		else -> emptyList()
	}
	val limit = if (filters.isEmpty()) 0 else 57
	if (!approvals) screen.search(this, 0, 20, left - limit)
	if (filters.isNotEmpty()) {
		val categories = listOf("") + filters
		val widths = categories.map { textWidth(filterLabel(it), 7) + 7 }
		val extra = left - widths.sum()
		if (approvals && extra >= 0) {
			var x = 0
			categories.forEachIndexed { i, key ->
				val width = widths[i] + (i + 1) * extra / categories.size - i * extra / categories.size
				button(x, 20, width - 1, 16, filterLabel(key), menu.filter == key) { screen.navigate("filter", key) }
				x += width
			}
		} else {
			val x = if (approvals) 0 else left - limit + 2
			button(x, 20, left - x, 16, filterLabel(menu.filter).copy().append(" ▾"), menu.filter.isNotEmpty()) {
				screen.open {
					val panel = modal(SEARCH(), 154, 61 + filters.size * 19)
					categories.forEachIndexed { i, category ->
						panel.button(9, 31 + i * 19, 136, 17, filterLabel(category), category == menu.filter) {
							dismiss()
							navigate("filter", category)
						}
					}
				}
			}
		}
	}
	val listHeight = h - 59
	val content = box(0, 39, left, listHeight, ColorRectTexture(Ink.line))
	if (screen.total > menu.pageSize) {
		content.addEventListener(UIEvents.MOUSE_WHEEL, { event ->
			if (event.deltaY != 0f) {
				event.hasHandler = true
				event.stopPropagation()
				screen.scroll(if (event.deltaY > 0) -1 else 1)
			}
		}, true)
		label(0, h - 17, left, 16, scrollRange(menu.offset, menu.pageSize, screen.total), Ink.muted, 7, Horizontal.CENTER)
	}
	if (menu.rows.isEmpty) content.label(2, 1, left - 4, listHeight - 2, EMPTY(), align = Horizontal.CENTER)
	menu.rows.forEachIndexed { index, item ->
		val cols = menu.columns
		val lines = menu.pageSize / cols
		val col = index % cols
		val line = index / cols
		val x = 1 + col * (left - 1) / cols
		val y = 1 + line * (listHeight - 1) / lines
		val rowWidth = (col + 1) * (left - 1) / cols - x
		val rowHeight = (line + 1) * (listHeight - 1) / lines - y + 1
		(val type, val key, val label, val review, val subtitle, val state, val category, val online) = item
		val cell = content.lineButton(x, y, rowWidth, rowHeight, index == screen.selectedIndex) {
			when (type) {
				RowType.TEAM -> screen.navigate("row", index.toString())
				RowType.LINK -> screen.navigate("tab", key)
				else -> screen.select(item)
			}
		}
		cell.setId("team_row_$index")
		if (assets) {
			val size = minOf(rowHeight - 14, 24)
			cell.rowIcon(item, tab, (rowWidth - size) / 2, 2, size)
			cell.label(3, rowHeight - 12, rowWidth - 6, 10, label, size = 7, align = Horizontal.CENTER)
			if (type == RowType.MACHINE) {
				cell.fill(
					rowWidth - 7,
					3,
					4,
					4,
					if (category == "FROZEN") {
						Ink.blue
					} else if (online) {
						Ink.green
					} else {
						Ink.muted
					},
				)
			}
		} else {
			val size = minOf(rowHeight - 5, 16)
			cell.rowIcon(item, tab, 4, (rowHeight - size) / 2, size)
			val textX = size + 8
			val stateWidth = if (state.string.isEmpty()) 0 else minOf(51, rowWidth / 3)
			val nameWidth = rowWidth - textX - stateWidth - 5
			val note = subtitle.string.isNotEmpty() && rowHeight >= 21
			cell.label(textX, if (note) 1 else 0, nameWidth, if (note) rowHeight / 2 else rowHeight - 1, label)
			if (note) {
				val sub = if (review == null) subtitle else TeamText.ITEM(item.code, subtitle)
				val caption = if (review != null && textWidth(sub, 7) > nameWidth) Component.literal(item.code) else sub
				cell.label(textX, rowHeight / 2, nameWidth, rowHeight / 2 - 1, caption, Ink.muted, 7)
			}
			if (stateWidth > 0) {
				cell.label(rowWidth - stateWidth - 4, 0, stateWidth, if (review != null) rowHeight / 2 else rowHeight - 1, state, item.color(), 7, Horizontal.RIGHT)
				if (review != null) cell.label(rowWidth - stateWidth - 4, rowHeight / 2, stateWidth, rowHeight / 2 - 1, Component.literal(timeLabel(review.submitted).substring(11, 16)), Ink.muted, 7, Horizontal.RIGHT)
			}
			if (type == RowType.MEMBER) cell.fill(3, rowHeight - 6, 4, 4, if (online) Ink.green else Ink.muted)
		}
	}
	val detail = box(left + 4, 20, side, h - 20, GuiTextures.BACKGROUND_INVERSE)
	if (row == null) {
		detail.label(4, 4, side - 8, 20, SELECT(), Ink.muted, align = Horizontal.CENTER)
	} else if (row.review != null) {
		detail.approval(screen, row, requireNotNull(row.review), side, h - 20)
	} else {
		detail.rowDetails(screen, row, side, h - 20)
	}
}

private fun Row.color() = when (category) {
	"PENDING" -> Ink.gold
	"REJECTED", "FAILED" -> Ink.red
	"APPROVED", "ACTIVE" -> Ink.green
	"FROZEN" -> Ink.blue
	else -> Ink.muted
}

private fun filterLabel(key: String): Component = when (key) {
	"" -> ALL()
	"joined" -> MY_TEAMS()
	"offers" -> OFFERED()
	"online" -> RecordLabel.ONLINE()
	"invites" -> RecordLabel.INVITES()
	"loaded" -> TeamText.ONLINE()
	"unloaded" -> TeamText.OFFLINE()
	else -> valueLabel(key)
}

private fun UIElement.rowDetails(screen: TerminalScreen, row: Row, w: Int, h: Int) {
	val tab = screen.menu.tab
	val detailWidth = w - 12
	rowIcon(row, tab, 6, 6, 20)
	label(30, 4, w - 36, 12, row.label, size = 9)
	label(30, 16, w - 36, 11, Component.literal(row.code.ifEmpty { row.key }), Ink.muted, 7)
	fill(5, 29, w - 10, 1, Ink.line)
	label(6, 32, detailWidth / 2, 11, row.subtitle)
	label(6 + detailWidth / 2, 32, detailWidth / 2, 11, row.state, row.color(), 8, Horizontal.RIGHT)
	var y = 45
	if (row.type == RowType.MACHINE && tab == TerminalTab.ASSETS) {
		val height = minOf(55, h - 116)
		val image = box(5, y, w - 10, height, GuiTextures.DISPLAY_FRAME)
		image.rowIcon(row, tab, (w - 10 - height + 9) / 2, 4, height - 9)
		y += height + 2
	}
	if (row.showPermissions) {
		label(6, y, detailWidth, 11, RecordLabel.RIGHTS(), Ink.muted)
		y += 12
		for ([index, right] in MachineAction.entries.withIndex()) {
			val x = 6 + index % 2 * (detailWidth / 2)
			val top = y + index / 2 * 11
			val allowed = right in row.permissions
			fill(x + 1, top + 3, 5, 5, if (allowed) Ink.green else Ink.muted)
			label(x + 9, top, detailWidth / 2 - 9, 10, valueLabel(right), if (allowed) Ink.text else Ink.muted, 7)
		}
		y += 46
	}
	val actions = row.actions
	val commands = if (actions.isEmpty) 0 else 19
	val bottom = h - 5 - commands
	val lines = if (row.type == RowType.MEMBER) listOf(if (row.online) RecordLabel.ONLINE() else RecordLabel.OFFLINE()) + row.details else row.details
	val capacity = ((bottom - y - 17) / 11).coerceAtLeast(0)
	lines.take(capacity).forEachIndexed { i, line -> label(6, y + i * 11, detailWidth, 11, line, size = 7) }
	when (row.type) {
		RowType.LINK -> {
			button(5, bottom - 17, w - 10, 17, VIEW(), true) { screen.navigate("tab", row.key) }
		}

		RowType.TEAM -> {
			button(5, bottom - 17, w - 10, 17, VIEW(), true) { screen.navigate("row", screen.selectedIndex.toString()) }
		}

		else -> {
			button(5, bottom - 17, w - 10, 17, DETAILS()) { screen.details(row) }
		}
	}
	rowActions(screen, row, w, h)
}

private fun UIElement.rowActions(screen: TerminalScreen, row: Row, w: Int, h: Int) {
	val actions = row.actions
	if (actions.isEmpty) return
	val first = actions.last()
	val split = actions.size > 1
	val half = (w - 12) / 2
	if (split) {
		button(5, h - 22, half, 17, if (actions.size == 2) actionLabel(actions.first()) else MORE()) {
			if (actions.size == 2) screen.runAction(actions.first(), row) else screen.actionMenu(actions, row)
		}.apply {
			setId("team_secondary")
			if (actions.first() in listOf("reject", "decline")) textStyle { it.textColor(Ink.red) }
		}
	}
	button(if (split) half + 7 else 5, h - 22, if (split) w - 12 - half else w - 10, 17, actionLabel(first), first !in listOf("ban", "remove", "reject", "decline")) {
		screen.runAction(first, row)
	}.apply {
		setId("team_row_action")
		if (first == "approve") {
			setButtonTextures(ColorRectTexture(0xFF317625.toInt()), ColorRectTexture(0xFF438A31.toInt()), ColorRectTexture(0xFF205719.toInt()))
			layout.paddingVertical(0f)
			textStyle { it.textColor(-1) }
		}
	}
}

private fun UIElement.approval(screen: TerminalScreen, row: Row, review: Review, w: Int, h: Int) {
	(val requester, val submitted, val impactText = impact, val device, val subject, val location, val votes, val required, val execution) = review
	requester.uuidOrNull()?.let { head(6, 6, 20, it) }
	label(30, 4, w - 91, 12, TeamText.ITEM(row.subtitle, row.label), size = 9)
	val timestamp = timeLabel(submitted)
	val stamp = TeamText.ITEM(row.code, timestamp)
	val date = if (textWidth(stamp, 7) <= w - 35) stamp else TeamText.ITEM(row.code, timestamp.substring(11))
	label(30, 16, w - 35, 11, date, Ink.muted, 7)
	label(w - 61, 4, 55, 12, row.state, row.color(), align = Horizontal.RIGHT)
	fill(5, 29, w - 10, 1, Ink.line)
	val narrow = h < 165
	val footer = h - if (row.actions.isEmpty) 5 else 24
	val impactHeight = if (narrow) 29 else 37
	val impact = box(6, 34, w - 12, impactHeight, ColorRectTexture(Ink.raised))
	impact.fill(0, 0, 2, impactHeight, Ink.blue)
	impact.label(6, 2, w - 22, 10, RecordLabel.IMPACT(), size = 8)
	val text = impactText.string
	val font = Minecraft.getInstance().font
	val lead = font.plainSubstrByWidth(text, (w - 22) * 9 / 8)
	val clipped = lead.length < text.length && !narrow
	impact.label(6, 14, w - 22, 10, if (clipped) Component.literal(lead) else impactText)
	if (clipped) impact.label(6, 24, w - 22, 10, Component.literal(text.drop(lead.length)))
	val y = impactHeight + 37
	val icon = minOf(24, footer - y - 36)
	if (icon > 10 && device.isNotEmpty()) {
		image(7, y, icon, icon, machineIcon(device))
		val space = w - icon - 17
		if (location != null && icon >= 21) {
			label(icon + 11, y, space, 11, subject, Ink.blue)
			label(icon + 11, y + 11, space, 10, location, Ink.muted, 7)
		} else {
			label(icon + 11, y, space, icon, subject, Ink.blue)
		}
	} else {
		label(6, y, w - 12, 14, RecordLabel.TARGET(subject), Ink.blue)
	}
	val line = footer - 29
	val third = (w - 12) / 3
	fill(6, line, w - 12, 1, Ink.line)
	label(6, line + 1, third, 11, RecordLabel.SUBMITTED(), Ink.green, 7)
	val tally = RecordLabel.VOTES(votes, required)
	label(6 + third, line + 1, third, 11, if (textWidth(tally, 7) <= third) tally else PAGE(votes, required), row.color(), 7, Horizontal.CENTER)
	val color = when (execution) {
		Execution.APPLIED -> Ink.green
		Execution.FAILED -> Ink.red
		else -> Ink.muted
	}
	label(w - third - 6, line + 1, third, 11, valueLabel(execution), color, 7, Horizontal.RIGHT)
	button(5, footer - 16, w - 10, 15, DETAILS()) { screen.details(row) }.setId("team_details")
	rowActions(screen, row, w, h)
}
