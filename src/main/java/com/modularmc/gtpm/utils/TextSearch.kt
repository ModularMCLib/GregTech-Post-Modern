package com.modularmc.gtpm.utils

import com.modularmc.gtpm.GTPM

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import me.towdium.jecharacters.utils.Match

import java.util.Locale
import java.util.function.Predicate

/** Each caller supplies its own keywords and how to read the corresponding text. */
class TextSearch<T> {
	private val fields = ObjectArrayList<Pair<String, (T) -> String>>()

	/** Register before filtering. Unqualified words search every field, including those with a keyword. */
	@JvmOverloads
	fun field(keyword: String = "", text: (T) -> String) {
		fields.add(keyword to text)
	}

	/** Compile once per edit. Longer keywords take precedence when prefixes overlap. */
	fun filter(query: String): Predicate<T> {
		val terms = ObjectArrayList<Pair<List<(T) -> String>, String>>()
		var start = 0
		val length = query.length
		while (start < length) {
			while (start < length && query[start].isWhitespace()) start++
			var end = start
			while (end < length && !query[end].isWhitespace()) end++
			if (end <= start) break
			val word = query.substring(start, end)
			start = end
			var prefix = ""
			for ([keyword] in fields) {
				if (keyword.length > prefix.length && word.startsWith(keyword, ignoreCase = true)) prefix = keyword
			}
			val term = word.substring(prefix.length).lowercase(Locale.ROOT)
			if (term.isEmpty()) continue
			val targets = fields.filter { (keyword, _) -> prefix.isEmpty() || keyword.equals(prefix, ignoreCase = true) }.map { it.second }
			if (targets.isEmpty()) return Predicate { false }
			terms.add(targets to term)
		}
		if (terms.isEmpty()) return Predicate { true }
		return Predicate { value ->
			terms.all { (targets, term) -> targets.any { text -> contains(text(value), term) } }
		}
	}

	private fun contains(text: String, term: String) = text.contains(term, ignoreCase = true) ||
		(GTPM.isClientSide() && GTPM.MODS.JECH.isLoaded && JechSupport.contains(text, term))

	private object JechSupport {
		fun contains(text: String, term: String) = Match.contains(text, term)
	}
}
