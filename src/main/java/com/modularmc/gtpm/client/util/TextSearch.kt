package com.modularmc.gtpm.client.util

import com.modularmc.gtpm.GTPM

import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import me.towdium.jecharacters.utils.Match

import java.util.function.Predicate

/** Client-side text search. Each caller supplies its own keywords and how to read the corresponding text. */
@OnlyIn(Dist.CLIENT)
class TextSearch<T> {
	private val fields = ObjectArrayList<Pair<String, (T) -> String>>()

	/** Register before filtering. Unqualified words search every field, including those with a keyword. */
	@JvmOverloads
	fun field(keyword: String = "", text: (T) -> String) {
		fields.add(keyword to text)
	}

	/** Compile once per edit. Longer keywords take precedence when prefixes overlap. */
	fun filter(query: String): Predicate<T> {
		val terms = ObjectArrayList<Predicate<T>>()
		for (word in query.splitToSequence(' ')) {
			if (word.isEmpty()) continue
			var prefix = ""
			for ([keyword] in fields) {
				if (keyword.length > prefix.length && word.startsWith(keyword)) prefix = keyword
			}
			val term = word.substring(prefix.length).lowercase()
			if (term.isEmpty()) continue
			terms.add { value ->
				fields.any { [keyword, text] -> (prefix.isEmpty() || prefix == keyword) && contains(text(value), term) }
			}
		}
		return Predicate { value -> terms.all { it.test(value) } }
	}

	private fun contains(text: String, term: String) = text.contains(term, ignoreCase = true) || (GTPM.MODS.JECH.isLoaded && Match.contains(text, term))
}
