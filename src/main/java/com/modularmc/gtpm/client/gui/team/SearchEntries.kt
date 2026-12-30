package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.common.team.terminal.Lookup
import com.modularmc.gtpm.common.team.terminal.Option
import com.modularmc.gtpm.common.team.terminal.TeamTerminal
import com.modularmc.gtpm.utils.TextSearch

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.ObjectArrayList

/** A single menu version supplies ordered batches. The server never needs the player's query or language. */
internal class SearchEntries(val source: Lookup, val request: Long) {
	private val entries = ObjectArrayList<Option>()
	private val matches = IntArrayList()

	val size get() = matches.size

	fun fetch(menu: TeamTerminal) {
		menu.rpcToServer("find", menu.nonce, menu.version, request, source.name, entries.size)
	}

	fun receive(menu: TeamTerminal, progress: () -> Unit): Boolean {
		(val id = request, val kind = source, val offset, val total, val values) = menu.suggestions
		if (id != request || kind != source.name || offset != entries.size) return false
		progress()
		entries.addAll(values)
		if (entries.size >= total || values.isEmpty()) return true
		fetch(menu)
		return false
	}

	fun filter(query: String) {
		val predicate = search.filter(query)
		matches.clear()
		entries.forEachIndexed { index, entry -> if (predicate.test(entry)) matches.add(index) }
	}

	operator fun get(index: Int): Option = entries[matches.getInt(index)]

	fun display(menu: TeamTerminal, first: Int) {
		val count = minOf(menu.pageSize, (size - first).coerceAtLeast(0))
		val positions = IntArray(count) { matches.getInt(first + it) }
		menu.rpcToServer("display", menu.nonce, menu.version, request, first, positions)
	}

	companion object {
		private val search = TextSearch<Option>().apply {
			field("id:", Option::key)
			field("id:", Option::code)
			field("name:") { it.label.string }
			field { it.context.string }
		}
	}
}
