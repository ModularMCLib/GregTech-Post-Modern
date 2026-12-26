package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

/** Scan symbols are single UTF-16 code units. Keep air, wildcard and controller markers out of the allocator. */
internal object DraftPalette {
	private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

	@JvmField
	val ANY = PatternPredicateDefinition("gtpm:any", "", Object2ObjectMaps.emptyMap(), ObjectList.of())

	@JvmField
	val AIR = PatternPredicateDefinition("gtpm:air", "", Object2ObjectMaps.emptyMap(), ObjectList.of())

	@JvmStatic
	fun predicate(draft: PatternDefinition, token: Char): PatternPredicateDefinition = when (token) {
		' ' -> ANY
		'#' -> AIR
		else -> draft.predicates.getValue(token)
	}

	@field:Trans(source = "Too many different block states. Select a smaller area.", translations = [Translation(MinecraftLocale.ZH_CN, "方块状态种类过多，请缩小选区。")])
	private const val STATES = "gtpm.multiblock.scan.states"

	@JvmStatic
	fun symbol(index: Int): Char {
		if (index < LETTERS.length) return LETTERS[index]
		val code = 0x4e00 + index - LETTERS.length
		require(code <= 0x9fff) { Component.translatable(STATES).string }
		return code.toChar()
	}

	@JvmStatic
	fun edit(draft: PatternDefinition, token: Char, value: PatternPredicateDefinition, cells: ObjectList<PatternLayoutCell>): PatternDefinition {
		require(token != '~' && token != '@') { RuleForm.tr("locked").string }
		if (cells.isEmpty() && token != ' ' && token != '#') {
			if (value == predicate(draft, token)) return draft
			val predicates = Char2ObjectLinkedOpenHashMap(draft.predicates)
			predicates[token] = value
			return draft.copy(predicates = predicates)
		}
		// Built-ins are local to each fragment and cannot be rebound through the host palette.
		val replacement = when (value) {
			ANY -> ' '

			AIR -> '#'

			else -> {
				var index = draft.predicates.size
				while (symbol(index) in draft.predicates || symbol(index).toString() in draft.parameters) index++
				symbol(index)
			}
		}
		val updated = if (replacement == ' ' || replacement == '#') {
			draft
		} else {
			val predicates = Char2ObjectLinkedOpenHashMap(draft.predicates)
			predicates[replacement] = value
			draft.copy(predicates = predicates)
		}
		if (cells.isEmpty()) {
			if (token == replacement) return draft
			var changed = false
			val result = DraftGeometry.rewrite(updated) { node ->
				if (node !is Fixed || node.layers.none { layer -> layer.any { token in it } }) return@rewrite null
				changed = true
				Fixed(node.layers.mapTo(ObjectArrayList()) { layer -> layer.mapTo(ObjectArrayList()) { it.replace(token, replacement) } })
			}
			return if (changed) result else draft
		}
		val byPath = Object2ObjectOpenHashMap<String, Fixed>()
		val edits = Reference2ObjectOpenHashMap<Fixed, Edits>()
		var changed = false
		for (cell in cells) {
			val source = cell.token.single()
			require(source != '~' && source != '@') { RuleForm.tr("locked").string }
			val fixed = byPath.getOrPut(cell.declarationPath) { section(draft, cell.declarationPath) }
			edits.getOrPut(fixed) { Edits(fixed) }.include(cell, source, replacement)
			if (predicate(draft, source) != value) changed = true
		}
		if (!changed) return draft
		return DraftGeometry.rewrite(updated) { node ->
			if (node is Fixed) edits[node]?.finish() else null
		}
	}

	/** Multiple instances of a repeat or chain can point to the same character in a declaration. */
	private class Edits(val fixed: Fixed) {
		private val layers = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<CharArray>>()

		fun include(cell: PatternLayoutCell, token: Char, replacement: Char) {
			val original = fixed.layers[cell.inner][cell.row]
			require(original[cell.column] == token) { RuleForm.tr("stale").string }
			val rows = layers.computeIfAbsent(cell.inner) { Int2ObjectOpenHashMap() }
			rows.computeIfAbsent(cell.row) { original.toCharArray() }[cell.column] = replacement
		}

		fun finish(): Fixed {
			val result = ObjectArrayList(fixed.layers)
			for (layer in layers.int2ObjectEntrySet()) {
				val rows = ObjectArrayList(result[layer.intKey])
				for (entry in layer.value.int2ObjectEntrySet()) {
					rows[entry.intKey] = entry.value.concatToString()
				}
				result[layer.intKey] = rows
			}
			return Fixed(result)
		}
	}

	/** A runtime instance may be repeated, rotated or attached. Its declaration always names the local template. */
	private fun section(draft: PatternDefinition, declaration: String): Fixed {
		val path = declaration.substringAfterLast("/fragment:")
		var node = if (path == declaration) draft.body else draft.fragments.getValue(path.substringBefore('/')).body
		var rest = path.substringAfter('/', "")
		while (node !is Fixed) {
			val part = rest.substringBefore('/')
			rest = rest.substringAfter('/', "")
			node = when (node) {
				is PatternNode.Sequence -> node.children[part.removePrefix("sequence[").removeSuffix("]").toInt()]

				is PatternNode.Repeat -> node.body

				is PatternNode.Placed -> node.body

				is PatternNode.Choice -> {
					val branch = rest.substringBefore('/')
					rest = rest.substringAfter('/', "")
					node.alternatives.first { it.id == branch }.node
				}

				else -> error(RuleForm.tr("stale").string)
			}
		}
		require(rest.isEmpty()) { RuleForm.tr("stale").string }
		return node
	}
}
