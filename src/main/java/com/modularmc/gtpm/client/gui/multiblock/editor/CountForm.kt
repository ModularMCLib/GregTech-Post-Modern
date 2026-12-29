package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternConstraint
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Assembly
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Function
import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object CountForm {
	@field:Trans(source = "Symbol or fact", translations = [Translation(MinecraftLocale.ZH_CN, "符号或事实标签")])
	private const val FACT = "fact"

	@field:Trans(source = "Count within", translations = [Translation(MinecraftLocale.ZH_CN, "统计范围")])
	private const val SCOPE = "scope"

	@field:Trans(source = "Min / max matches", translations = [Translation(MinecraftLocale.ZH_CN, "最少 / 最多匹配数")])
	private const val AMOUNT = "amount"

	@field:Trans(source = "Failure message (optional)", translations = [Translation(MinecraftLocale.ZH_CN, "不满足时的提示（可选）")])
	private const val MESSAGE = "message"

	fun show(form: RuleForm, draft: PatternDefinition, index: Int): Supplier<PatternDefinition> {
		val labels = ObjectArrayList<String>()
		for (item in draft.constraints) {
			val rule = item as PatternConstraint.Count
			labels.add(rule.fact + "  ·  " + rule.minimum + " – " + rule.maximum)
		}
		val selected = if (index < labels.size) index else -1
		form.target(labels, selected)
		val rule = if (selected < 0) null else draft.constraints.get(selected) as PatternConstraint.Count
		val choices = facts(draft)
		val fact: Selector<String> = form.choice<String>(
			RuleForm.tr(FACT),
			choices,
			if (rule == null) choices.first() else rule.fact,
			Function { key: String ->
				if (key.startsWith("token:") && key.length == 7 &&
					draft.predicates.containsKey(key.get(6))
				) {
					PredicateForm.label(draft, key.get(6))
				} else {
					Component.literal(key)
				}
			},
		)
		val scope: Selector<PatternConstraint.Scope> = form.choice<PatternConstraint.Scope>(
			RuleForm.tr(SCOPE),
			scopes(draft),
			if (rule == null) PatternConstraint.Scope.All else rule.scope,
			Function { obj: PatternConstraint.Scope -> CountForm.label(obj) },
		)
		val amount = form.bounds(
			RuleForm.tr(AMOUNT),
			if (rule == null) 1 else rule.minimum,
			if (rule == null) 65536 else rule.maximum,
			0,
			65536,
		)
		val message = form.field(RuleForm.tr(MESSAGE), if (rule == null) "" else rule.message)
		if (rule != null) form.removeRule(Supplier { change(draft, selected, null) })
		return Supplier {
			val bounds = amount.read(0, 65536)
			change(
				draft,
				selected,
				PatternConstraint.Count(
					fact.getValue()!!,
					scope.getValue()!!,
					bounds[0],
					bounds[1],
					message.getText().trim(),
				),
			)
		}
	}

	private fun facts(draft: PatternDefinition): ObjectList<String> {
		val keys = ObjectLinkedOpenHashSet<String>()
		for (entry in draft.predicates.char2ObjectEntrySet()) {
			keys.add("token:" + entry.getCharKey())
			keys.addAll(entry.value.facts)
			val part: PartRule? = PartRule.read(entry.value)
			if (part != null) {
				keys.add("part")
				keys.add("part." + part.ability)
			}
		}
		keys.add("token:#")
		keys.add("token:~")
		return ObjectArrayList<String>(keys)
	}

	private fun scopes(draft: PatternDefinition): ObjectList<PatternConstraint.Scope> {
		val result = ObjectArrayList<PatternConstraint.Scope>()
		result.add(PatternConstraint.Scope.All)
		for (node in nodes(draft)) {
			if (node is PatternNode.Repeat) {
				result.add(PatternConstraint.Scope.Repeat(node.id))
				result.add(PatternConstraint.Scope.Node(node.id))
			} else if (node is PatternNode.Choice) {
				result.add(PatternConstraint.Scope.Node(node.id))
			} else if (node is Assembly) {
				for (slot in node.slots) result.add(PatternConstraint.Scope.Node(slot.id))
			}
		}
		for (name in draft.fragments.keys) result.add(PatternConstraint.Scope.Fragment(name))
		return result
	}

	@field:Trans(source = "Entire structure", translations = [Translation(MinecraftLocale.ZH_CN, "整个结构")])
	private const val SCOPE_ALL = "scope_all"

	@field:Trans(source = "Repeat group · %s", translations = [Translation(MinecraftLocale.ZH_CN, "整组重复段 · %s")])
	private const val SCOPE_REPEAT = "scope_repeat"

	@field:Trans(source = "Each instance · %s", translations = [Translation(MinecraftLocale.ZH_CN, "每个实例 · %s")])
	private const val SCOPE_NODE = "scope_node"

	@field:Trans(source = "Fragment · %s", translations = [Translation(MinecraftLocale.ZH_CN, "片段 · %s")])
	private const val SCOPE_FRAGMENT = "scope_fragment"

	private fun label(scope: PatternConstraint.Scope): Component = when (scope) {
		PatternConstraint.Scope.All -> RuleForm.tr(SCOPE_ALL)
		is PatternConstraint.Scope.Node -> RuleForm.tr(SCOPE_NODE, scope.id)
		is PatternConstraint.Scope.Repeat -> RuleForm.tr(SCOPE_REPEAT, scope.id)
		is PatternConstraint.Scope.Fragment -> RuleForm.tr(SCOPE_FRAGMENT, scope.id)
	}

	@field:Trans(source = "Remove the constraint on %s first.", translations = [Translation(MinecraftLocale.ZH_CN, "请先移除 %s 的数量约束。")])
	private const val USED_SCOPE = "used_scope"

	fun validate(draft: PatternDefinition) {
		if (draft.constraints.isEmpty()) return
		val scopes = scopes(draft)
		val facts = facts(draft)
		for (constraint in draft.constraints) {
			val count = constraint as PatternConstraint.Count
			require(scopes.contains(count.scope)) {
				RuleForm.tr(USED_SCOPE, label(count.scope)).string
			}
			require(facts.contains(count.fact)) { RuleForm.tr(USED_SCOPE, count.fact).string }
		}
	}

	fun change(draft: PatternDefinition, index: Int, value: PatternConstraint.Count?): PatternDefinition {
		val constraints = ObjectArrayList<PatternConstraint>(draft.constraints)
		if (value == null) {
			constraints.removeAt(index)
		} else if (index < 0) {
			constraints.add(value)
		} else {
			constraints.set(index, value)
		}
		return draft.copy(
			draft.key, draft.axes, draft.orientation, draft.origin,
			draft.parameters, draft.fragments, draft.predicates, draft.body, constraints,
			draft.measurements, draft.sizeConstraints,
		)
	}
}
