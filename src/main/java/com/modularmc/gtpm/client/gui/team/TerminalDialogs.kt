package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.common.team.TeamText
import com.modularmc.gtpm.common.team.actionLabel
import com.modularmc.gtpm.common.team.terminal.*
import com.modularmc.gtpm.common.team.terminal.TerminalText.*

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal

internal fun TerminalScreen.actionMenu(actions: List<String>, row: Row? = null) {
	choose(row?.label ?: ACTIONS(), actions.map { Option(it, actionLabel(it)) }) { runAction(it.key, row) }
}

/** Short, local choices reuse the same modal navigation as server-backed lookups. */
internal fun TerminalScreen.choose(title: Component, options: List<Option>, current: String = "", select: (Option) -> Unit) {
	val back = returnToCurrent()
	val size = 8
	var offset = options.indexOfFirst { it.key == current }.coerceAtLeast(0) / size * size
	open {
		val pages = options.size > size
		val h = 40 + minOf(size, options.size) * 19 + if (pages) 20 else 0
		val panel = modal(title, 220, h, back)
		options.drop(offset).take(size).forEachIndexed { i, option ->
			(val key, val label, val enabled) = option
			panel.button(9, 31 + i * 19, 202, 17, label, key == current, enabled) {
				back()
				select(option)
			}.apply {
				setId("team_option_$i")
				style.tooltips(label, Component.literal(key))
			}
		}
		if (pages) {
			panel.pager(9, h - 24, 202, offset, options.size, size) {
				offset = it
				redraw()
			}
		}
	}
}

internal fun TerminalScreen.details(row: Row) {
	(val key, val label, val code, val subtitle, val state, val type, val online, val details) = row
	val lines = buildList {
		add(label)
		if (code.isNotEmpty()) add(Component.literal(code))
		if (subtitle.string.isNotEmpty()) add(subtitle)
		if (state.string.isNotEmpty()) add(state)
		when (type) {
			RowType.MEMBER -> add(if (online) RecordLabel.ONLINE() else RecordLabel.OFFLINE())
			RowType.MACHINE -> add(if (online) TeamText.ONLINE() else TeamText.OFFLINE())
			else -> Unit
		}
		addAll(details)
		if (key.isNotEmpty()) add(Component.literal(key))
	}
	var copied = false
	review(DETAILS(), lines, { if (copied) FormLabel.COPIED() else FormLabel.COPY() }, ::dismiss) {
		Minecraft.getInstance().keyboardHandler.clipboard = key
		copied = true
		redraw()
	}
}

internal fun TerminalScreen.review(title: Component, records: List<Component>, primary: () -> Component, back: () -> Unit, confirm: () -> Unit) {
	val font = Minecraft.getInstance().font
	val lines = records.flatMap { record ->
		buildList {
			var text = record.string
			while (text.isNotEmpty()) {
				val part = font.plainSubstrByWidth(text, 293)
				if (part.isEmpty()) break
				val space = part.lastIndexOf(' ')
				val end = if (part.length < text.length && space > part.length / 2) space else part.length
				add(Component.literal(part.take(end)))
				text = text.drop(end).trimStart()
			}
		}
	}
	val page = 11
	var offset = 0
	open {
		val h = 67 + minOf(page, lines.size) * 12 + if (lines.size > page) 18 else 0
		val panel = modal(title, 286, h, back)
		lines.drop(offset).take(page).forEachIndexed { i, text ->
			panel.label(11, 31 + i * 12, 264, 12, text, if (i + offset == 0) Ink.blue else Ink.text)
		}
		if (lines.isEmpty()) panel.label(10, 30, 266, 12, EMPTY(), align = Horizontal.CENTER)
		if (lines.size > page) {
			panel.pager(81, h - 45, 124, offset, lines.size, page) {
				offset = it
				redraw()
			}
		}
		panel.button(9, h - 26, 131, 18, BACK(), click = back)
		panel.button(143, h - 26, 134, 18, primary(), true, click = confirm).setId("team_confirm")
	}
}
