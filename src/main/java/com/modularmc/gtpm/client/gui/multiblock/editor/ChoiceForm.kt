package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.replace

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "branch",
			source = "Branch",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "分支")],
		), Variant(
			id = "variant",
			source = "Variant ID",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "变体 ID")],
		), Variant(
			id = "from",
			source = "Replace symbol",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "将此符号")],
		), Variant(
			id = "to",
			source = "With",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "替换为")],
		), Variant(
			id = "order",
			source = "Matching order",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "匹配顺序")],
		), Variant(
			id = "auto_order",
			source = "Try all variants",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "尝试所有变体")],
		), Variant(
			id = "original_first",
			source = "Original first",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "原始变体优先")],
		), Variant(
			id = "new_first",
			source = "New variant first",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "新增变体优先")],
		), Variant(
			id = "op",
			source = "Action",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "操作")],
		), Variant(
			id = "append",
			source = "Add variant",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "新增变体")],
		), Variant(
			id = "modify",
			source = "Replace symbols",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "修改符号")],
		), Variant(
			id = "prefer",
			source = "Match this first",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "优先匹配此变体")],
		), Variant(
			id = "drop",
			source = "Delete variant",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "删除此变体")],
		), Variant(
			id = "branch_source",
			source = "Source variant",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "源变体")],
		), Variant(
			id = "unchanged",
			source = "No symbols changed. Check the section and both symbols.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "符号没有变化，请检查区段和替换目标。")],
		), Variant(
			id = "nested",
			source = "This variant has nested rules. Edit its sections directly.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "此变体含嵌套规则，请直接编辑对应区段。")],
		), Variant(
			id = "duplicate_variant",
			source = "This variant already exists.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "该变体已存在。")],
		), Variant(
			id = "keep_variant",
			source = "Keep this variant only",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "只保留选中变体")],
		),
	],
)
internal object ChoiceForm {
	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val choices = ObjectArrayList<PatternNode.Choice>()
		val sections = ObjectArrayList<Fixed>()
		val ids = ObjectArrayList<String>()
		for (node in nodes(draft)) {
			if (node is PatternNode.Choice) {
				choices.add(node)
				ids.add(node.id)
			} else if (node is Fixed) {
				sections.add(node)
			}
		}
		val selected = if (index < choices.size) index else -1
		form.target(ids, selected)
		val current = if (selected < 0) null else choices.get(selected)
		val name = if (current == null) form.field(RuleForm.tr("name"), "branch_" + (ids.size + 1)) else null
		val part: Supplier<Fixed>? = if (current == null) form.section(sections) else null
		val action: Selector<String>? = if (current == null) {
			null
		} else {
			form.choice<String>(
				RuleForm.tr("op"),
				ObjectList.of<String>("append", "modify", "prefer", "auto_order", "drop", "keep_variant"),
				"append",
				Function { key: String -> RuleForm.tr(key) },
			)
		}
		val source = if (current == null) {
			null
		} else {
			form.choice<PatternNode.Choice.Alternative>(
				RuleForm.tr("branch_source"),
				current.alternatives,
				current.alternatives.first(),
				Function { item: PatternNode.Choice.Alternative -> Component.literal(item.id) },
			)
		}
		val id = form.field(
			RuleForm.tr("variant"),
			"variant_" + (if (current == null) 1 else current.alternatives.size),
		)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == "append" })
		val from: Supplier<Char> = PredicateForm.symbol(form, RuleForm.tr("from"), draft, 'A', true)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == "append" || action.getValue() == "modify" })
		val to: Supplier<Char> = PredicateForm.symbol(form, RuleForm.tr("to"), draft, '#', true)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == "append" || action.getValue() == "modify" })
		val order: Selector<String>? = if (current ==
			null
		) {
			form.choice<String>(
				RuleForm.tr("order"),
				ObjectList.of<String>("auto_order", "original_first", "new_first"),
				"auto_order",
				Function { key: String -> RuleForm.tr(key) },
			)
		} else {
			null
		}
		return Supplier {
			if (current != null) {
				val op = action!!.getValue()
				return@Supplier ChoiceForm.edit(
					draft,
					current,
					source!!.getValue()!!,
					op!!,
					if (op == "append") RuleForm.identifier(id) else "",
					from.get(),
					to.get(),
				)
			}
			val key: String = RuleForm.identifier(checkNotNull(name))
			require(!ids.contains(key)) { RuleForm.tr("duplicate", key).string }
			ChoiceForm.create(
				draft,
				key,
				part!!.get(),
				RuleForm.identifier(id),
				from.get(),
				to.get(),
				order!!.getValue()!!,
			)
		}
	}

	fun create(draft: PatternDefinition, id: String, section: Fixed, variant: String, from: Char, to: Char, order: String): PatternDefinition {
		require("base" != variant) { RuleForm.tr("duplicate", variant).string }
		val alternatives = ObjectArrayList.of<PatternNode.Choice.Alternative>(
			PatternNode.Choice.Alternative("base", section),
			PatternNode.Choice.Alternative(variant, substitute(section, from, to)),
		)
		if ("new_first" == order) alternatives.addFirst(alternatives.removeLast())
		return replace(draft, section, choice(id, alternatives, "auto_order" != order))
	}

	fun edit(draft: PatternDefinition, current: PatternNode.Choice, source: PatternNode.Choice.Alternative, operation: String, name: String, from: Char, to: Char): PatternDefinition {
		val alternatives = ObjectArrayList<PatternNode.Choice.Alternative>(current.alternatives)
		var ordered = !current.priority.isEmpty()
		when (operation) {
			"prefer" -> {
				alternatives.remove(source)
				alternatives.addFirst(source)
				ordered = true
			}

			"drop" -> alternatives.remove(source)

			"auto_order" -> ordered = false

			"keep_variant" -> {
				return replace(draft, current, source.node)
			}

			"append", "modify" -> {
				val replacement = substitute(source.node, from, to)
				val add = operation == "append"
				for (alt in alternatives) {
					require(!((add && alt.id == name) || alt.node == replacement)) {
						RuleForm.tr(
							"duplicate_variant",
						).string
					}
				}
				if (add) {
					alternatives.add(PatternNode.Choice.Alternative(name, replacement))
				} else {
					alternatives.set(
						alternatives.indexOf(source),
						PatternNode.Choice.Alternative(source.id, replacement),
					)
				}
			}

			else -> throw IllegalArgumentException(operation)
		}
		return replace(
			draft,
			current,
			if (alternatives.size == 1) alternatives.first().node else choice(current.id, alternatives, ordered),
		)
	}

	private fun choice(id: String, alternatives: ObjectList<PatternNode.Choice.Alternative>, ordered: Boolean): PatternNode.Choice {
		val priority = if (ordered) {
			alternatives.stream().map<String>(PatternNode.Choice.Alternative::id)
				.collect(ObjectArrayList.toList<String>())
		} else {
			ObjectList.of<String>()
		}
		return PatternNode.Choice(id, alternatives, priority)
	}

	private fun substitute(node: PatternNode, from: Char, to: Char): Fixed {
		require(node is Fixed) { RuleForm.tr("nested").string }
		val layers = ObjectArrayList<ObjectList<String>>(node.depth())
		for (layer in node.layers) {
			val rows = ObjectArrayList<String>(node.height())
			for (row in layer) rows.add(row.replace(from, to))
			layers.add(rows)
		}
		require(node.layers != layers) { RuleForm.tr("unchanged").string }
		return Fixed(layers)
	}
}
