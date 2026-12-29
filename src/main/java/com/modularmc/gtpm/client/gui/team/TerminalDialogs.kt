package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.gui.element.Ink
import com.modularmc.gtpm.api.gui.element.button
import com.modularmc.gtpm.api.gui.element.label
import com.modularmc.gtpm.api.gui.element.scrollRows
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
	val visible = minOf(8, options.size)
	var first = (options.indexOfFirst { it.key == current } - visible / 2).coerceIn(0, options.size - visible)
	open {
		val h = 40 + visible * 19 + if (options.size > visible) 20 else 0
		val panel = modal(title, 220, h, back)
		val range = if (options.size > visible) panel.label(9, h - 24, 202, 16, scrollRange(first, visible, options.size), Ink.muted, 7, Horizontal.CENTER) else null
		val list = panel.scrollRows("team_options", 9, 31, 202, 19, visible, options.size, first) {
			first = it
			range?.setText(scrollRange(it, visible, options.size))
		}
		options.forEachIndexed { i, option ->
			(val key, val label, val enabled) = option
			list.button(0, i * 19, 202, 17, label, key == current, enabled) {
				back()
				select(option)
			}.apply {
				setId("team_option_$i")
				style.tooltips(label, Component.literal(key))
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
	val visible = minOf(11, lines.size)
	var first = 0
	open {
		val h = 67 + visible * 12 + if (lines.size > visible) 18 else 0
		val panel = modal(title, 286, h, back)
		val range = if (lines.size > visible) panel.label(10, h - 45, 266, 16, scrollRange(first, visible, lines.size), Ink.muted, 7, Horizontal.CENTER) else null
		val body = panel.scrollRows("team_review_lines", 11, 31, 264, 12, visible, lines.size, first) {
			first = it
			range?.setText(scrollRange(it, visible, lines.size))
		}
		lines.forEachIndexed { i, text ->
			body.label(0, i * 12, 264, 12, text, if (i == 0) Ink.blue else Ink.text)
		}
		if (lines.isEmpty()) panel.label(10, 30, 266, 12, EMPTY(), align = Horizontal.CENTER)
		panel.button(9, h - 26, 131, 18, BACK(), click = back)
		panel.button(143, h - 26, 134, 18, primary(), true, click = confirm).setId("team_confirm")
	}
}
