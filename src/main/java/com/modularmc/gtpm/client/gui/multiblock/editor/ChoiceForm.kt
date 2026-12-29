package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.replace

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object ChoiceForm {
	@field:Trans(source = "Variant ID", translations = [Translation(MinecraftLocale.ZH_CN, "变体 ID")])
	private const val VARIANT = "variant"

	@field:Trans(source = "Replace symbol", translations = [Translation(MinecraftLocale.ZH_CN, "将此符号")])
	private const val FROM = "from"

	@field:Trans(source = "With", translations = [Translation(MinecraftLocale.ZH_CN, "替换为")])
	private const val TO = "to"

	@field:Trans(source = "Matching order", translations = [Translation(MinecraftLocale.ZH_CN, "匹配顺序")])
	private const val ORDER = "order"

	@field:Trans(source = "Try all variants", translations = [Translation(MinecraftLocale.ZH_CN, "尝试所有变体")])
	private const val AUTO_ORDER = "auto_order"

	@field:Trans(source = "Original first", translations = [Translation(MinecraftLocale.ZH_CN, "原始变体优先")])
	private const val ORIGINAL_FIRST = "original_first"

	@field:Trans(source = "New variant first", translations = [Translation(MinecraftLocale.ZH_CN, "新增变体优先")])
	private const val NEW_FIRST = "new_first"

	@field:Trans(source = "Action", translations = [Translation(MinecraftLocale.ZH_CN, "操作")])
	private const val OP = "op"

	@field:Trans(source = "Add variant", translations = [Translation(MinecraftLocale.ZH_CN, "新增变体")])
	private const val APPEND = "append"

	@field:Trans(source = "Replace symbols", translations = [Translation(MinecraftLocale.ZH_CN, "修改符号")])
	private const val MODIFY = "modify"

	@field:Trans(source = "Match this first", translations = [Translation(MinecraftLocale.ZH_CN, "优先匹配此变体")])
	private const val PREFER = "prefer"

	@field:Trans(source = "Delete variant", translations = [Translation(MinecraftLocale.ZH_CN, "删除此变体")])
	private const val DROP = "drop"

	@field:Trans(source = "Source variant", translations = [Translation(MinecraftLocale.ZH_CN, "源变体")])
	private const val BRANCH_SOURCE = "branch_source"

	@field:Trans(source = "Keep this variant only", translations = [Translation(MinecraftLocale.ZH_CN, "只保留选中变体")])
	private const val KEEP_VARIANT = "keep_variant"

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
				RuleForm.tr(OP),
				ObjectList.of<String>(APPEND, MODIFY, PREFER, AUTO_ORDER, DROP, KEEP_VARIANT),
				APPEND,
				Function { key: String -> RuleForm.tr(key) },
			)
		}
		val source = if (current == null) {
			null
		} else {
			form.choice<PatternNode.Choice.Alternative>(
				RuleForm.tr(BRANCH_SOURCE),
				current.alternatives,
				current.alternatives.first(),
				Function { item: PatternNode.Choice.Alternative -> Component.literal(item.id) },
			)
		}
		val id = form.field(
			RuleForm.tr(VARIANT),
			"variant_" + (if (current == null) 1 else current.alternatives.size),
		)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == APPEND })
		val from: Supplier<Char> = PredicateForm.symbol(form, RuleForm.tr(FROM), draft, 'A', true)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == APPEND || action.getValue() == MODIFY })
		val to: Supplier<Char> = PredicateForm.symbol(form, RuleForm.tr(TO), draft, '#', true)
		form.visibleWhen(BooleanSupplier { action == null || action.getValue() == APPEND || action.getValue() == MODIFY })
		val order: Selector<String>? = if (current ==
			null
		) {
			form.choice<String>(
				RuleForm.tr(ORDER),
				ObjectList.of<String>(AUTO_ORDER, ORIGINAL_FIRST, NEW_FIRST),
				AUTO_ORDER,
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
					if (op == APPEND) RuleForm.identifier(id) else "",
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
		if (NEW_FIRST == order) alternatives.addFirst(alternatives.removeLast())
		return replace(draft, section, choice(id, alternatives, AUTO_ORDER != order))
	}

	@field:Trans(source = "This variant already exists.", translations = [Translation(MinecraftLocale.ZH_CN, "该变体已存在。")])
	private const val DUPLICATE_VARIANT = "duplicate_variant"

	fun edit(draft: PatternDefinition, current: PatternNode.Choice, source: PatternNode.Choice.Alternative, operation: String, name: String, from: Char, to: Char): PatternDefinition {
		val alternatives = ObjectArrayList<PatternNode.Choice.Alternative>(current.alternatives)
		var ordered = !current.priority.isEmpty()
		when (operation) {
			PREFER -> {
				alternatives.remove(source)
				alternatives.addFirst(source)
				ordered = true
			}

			DROP -> alternatives.remove(source)

			AUTO_ORDER -> ordered = false

			KEEP_VARIANT -> {
				return replace(draft, current, source.node)
			}

			APPEND, MODIFY -> {
				val replacement = substitute(source.node, from, to)
				val add = operation == APPEND
				for (alt in alternatives) {
					require(!((add && alt.id == name) || alt.node == replacement)) {
						RuleForm.tr(
							DUPLICATE_VARIANT,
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

	@field:Trans(source = "No symbols changed. Check the section and both symbols.", translations = [Translation(MinecraftLocale.ZH_CN, "符号没有变化，请检查区段和替换目标。")])
	private const val UNCHANGED = "unchanged"

	@field:Trans(source = "This variant has nested rules. Edit its sections directly.", translations = [Translation(MinecraftLocale.ZH_CN, "此变体含嵌套规则，请直接编辑对应区段。")])
	private const val NESTED = "nested"

	private fun substitute(node: PatternNode, from: Char, to: Char): Fixed {
		require(node is Fixed) { RuleForm.tr(NESTED).string }
		val layers = ObjectArrayList<ObjectList<String>>(node.depth())
		for (layer in node.layers) {
			val rows = ObjectArrayList<String>(node.height())
			for (row in layer) rows.add(row.replace(from, to))
			layers.add(rows)
		}
		require(node.layers != layers) { RuleForm.tr(UNCHANGED).string }
		return Fixed(layers)
	}
}
