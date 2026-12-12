package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition

import net.minecraft.network.chat.Component

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList

/** Scan symbols are single UTF-16 code units. Keep air, wildcard and controller markers out of the allocator. */
internal object DraftPalette {
	private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

	@JvmStatic
	fun symbol(index: Int): Char {
		if (index < LETTERS.length) return LETTERS[index]
		val code = 0x4e00 + index - LETTERS.length
		require(code <= 0x9fff) { Component.translatable("gtpm.multiblock.scan.states").string }
		return code.toChar()
	}

	@JvmStatic
	fun edit(draft: PatternDefinition, token: Char, value: PatternPredicateDefinition, cell: PatternLayoutCell?): PatternDefinition {
		require(token != '~' && token != '@') { RuleForm.tr("locked").string }
		if (value == draft.predicates[token]) return draft
		val predicates = Char2ObjectLinkedOpenHashMap(draft.predicates)
		val changed = if (cell == null) {
			predicates[token] = value
			draft
		} else {
			val fixed = section(draft, cell.declarationPath)
			val layers = ObjectArrayList(fixed.layers)
			val rows = ObjectArrayList(layers[cell.inner])
			val row = StringBuilder(rows[cell.row])
			require(row[cell.column] == token) { RuleForm.tr("stale").string }
			var index = predicates.size - if ('#' in predicates) 1 else 0
			while (symbol(index) in predicates || symbol(index).toString() in draft.parameters) index++
			val replacement = symbol(index)
			predicates[replacement] = value
			row[cell.column] = replacement
			rows[cell.row] = row.toString()
			layers[cell.inner] = rows
			DraftGeometry.replace(draft, fixed, Fixed(layers))
		}
		val result = changed.copy(predicates = predicates)
		return if (predicates.size == draft.predicates.size) result else DraftModules.rebind(result)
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
