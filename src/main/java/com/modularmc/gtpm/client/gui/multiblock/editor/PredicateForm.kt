package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.edit
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.predicate

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "symbol",
			source = "Symbol · all matching cells",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "符号 · 所有同符号方块")],
		), Variant(
			id = "test",
			source = "Match by",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "匹配方式")],
		), Variant(
			id = "block",
			source = "Block",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块")],
		), Variant(
			id = "scanned",
			source = "Original scan",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "扫描时的方块状态")],
		), Variant(
			id = "block_tag",
			source = "Block tag",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块标签")],
		), Variant(
			id = "part",
			source = "Part ability",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "部件能力")],
		), Variant(
			id = "coil",
			source = "Heating coil",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "加热线圈")],
		), Variant(
			id = "air",
			source = "Must be air",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "必须空气")],
		), Variant(
			id = "any",
			source = "Any (including air)",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "任意（含空气）")],
		), Variant(
			id = "id",
			source = "Block or tag ID",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块或标签 ID")],
		), Variant(
			id = "facts",
			source = "Fact names (comma-separated)",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "事实标签（用逗号分隔）")],
		), Variant(
			id = "keep",
			source = "Keep current rule",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保留当前规则")],
		), Variant(
			id = "empty_id",
			source = "Enter an ID for this rule.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请填写该规则所需的 ID。")],
		), Variant(
			id = "selected_symbol",
			source = "Selected symbol",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选中的符号")],
		), Variant(
			id = "apply_to",
			source = "Apply to",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "作用范围")],
		), Variant(
			id = "cell",
			source = "Template cell · %s, %s, %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "模板此格 · %s, %s, %s")],
		), Variant(
			id = "all_cells",
			source = "All cells marked %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "所有标为 %s 的位置")],
		), Variant(
			id = "template_tip",
			source = "W / H / D relative to the controller. Repeated instances share this cell.",
			translations = [
				Translation(
					locale = MinecraftLocale.ZH_CN,
					text = "坐标为相对主机的宽 / 高 / 深。重复段和链式模块中的同一模板格会一起改变。",
				),
			],
		), Variant(
			id = "stale",
			source = "Select the block again in the updated preview.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请在更新后的预览中重新选择方块。")],
		), Variant(
			id = "batch",
			source = "%s cells · start from %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "批量编辑 %s 格 · 以 %s 为准")],
		),
	],
)
internal object PredicateForm {
	fun show(form: RuleForm, source: PatternDefinition, draft: PatternDefinition, selected: Char, picked: ObjectList<PatternLayoutCell>, select: Consumer<Char>): Supplier<PatternDefinition> {
		val symbols = symbols(draft, true)
		val token = if (symbols.contains(selected)) selected else symbols.first()
		val current = predicate(draft, token)
		val sourceLabel =
			if (token == ' ' || token == '#') label(draft, token) else Component.literal(Character.toString(token))
		val group = picked.size > 1
		if (group) {
			form.notice(RuleForm.tr("batch", picked.size, sourceLabel))
		} else {
			val picker: Selector<Char> = form.select<Char>(
				RuleForm.tr(if (picked.isEmpty()) "symbol" else "selected_symbol"),
				symbols,
				token,
				Function { key: Char -> label(draft, key) },
			)
			picker.setOnValueChanged(
				Consumer { key: Char? ->
					picker.setValue(token, false)
					select.accept(key!!)
				},
			)
		}
		val scope: Selector<Boolean>? = if (picked.size != 1) {
			null
		} else {
			form.choice<Boolean>(
				RuleForm.tr("apply_to"),
				ObjectList.of<Boolean>(true, false),
				true,
				Function { single: Boolean ->
					if (single) {
						RuleForm.tr(
							"cell",
							picked.first().width,
							picked.first().height,
							picked.first().depth,
						)
					} else {
						RuleForm.tr("all_cells", sourceLabel)
					}
				},
			)
		}
		if (scope != null) scope.style.tooltips(RuleForm.tr("template_tip"))
		val part: PartRule? = PartRule.read(current)
		val modes = ObjectArrayList.of<String>(
			"block",
			"block_state",
			"block_tag",
			"part",
			"casing_part",
			"coil",
			"air",
			"any",
		)
		// Only named scan symbols have an original block state. A reserved void can have several origins.
		if (!group && source.predicates.containsKey(token)) modes.add("scanned")
		var type: String = current.type.substring(current.type.indexOf(':') + 1)
		if (part != null && !part.casings.isEmpty()) type = "casing_part"
		if (!modes.contains(type) || (type == "part" && part == null)) {
			type = "keep"
			modes.addFirst(type)
		}
		val mode: Selector<String> = form.choice<String>(
			RuleForm.tr("test"),
			modes,
			type,
			Function { key: String -> RuleForm.tr(key) },
		)
		val id = form.field(
			RuleForm.tr("id"),
			if (part == null) argument(current) else part.casings.joinToString(", "),
		)
		form.visibleWhen(BooleanSupplier { PredicateForm.needsId(mode.getValue()!!) || mode.getValue() == "keep" })
		id.setActive(needsId(type))
		mode.setOnValueChanged(Consumer { value: String -> id.setActive(PredicateForm.needsId(value)) })
		CandidateBlocks.show(form, source, mode, id)
		val facts = form.field(RuleForm.tr("facts"), current.facts.joinToString(", "))
		val partFields: Supplier<PatternPredicateDefinition> = PartRule.show(form, mode, id, part)
		val state = BlockStateFields(form, current, mode, id)
		return Supplier {
			val aliases = facts.text.splitToSequence(',').map(String::trim).filter(String::isNotEmpty).distinct().toCollection(ObjectArrayList())
			val value = when (val chosen = checkNotNull(mode.value)) {
				"scanned" -> DraftPalette.predicate(source, token)
				"keep" -> current
				"part", "casing_part" -> partFields.get()
				"block_state" -> state.predicate()
				else -> predicate(chosen, id.text.trim())
			}
			val edited = value.copy(value.type, current.name, value.properties, aliases)
			if (!group && edited == current) return@Supplier draft
			edit(
				draft,
				token,
				edited,
				if (scope != null && !scope.getValue()!!) ObjectList.of<PatternLayoutCell>() else picked,
			)
		}
	}

	private fun symbols(draft: PatternDefinition, allowAny: Boolean): ObjectArrayList<Char> {
		val values: ObjectArrayList<Char> = ObjectArrayList<Char>(draft.predicates.keys)
		if (allowAny) values.add(Character.valueOf(' '))
		values.add(Character.valueOf('#'))
		return values
	}

	fun symbol(form: RuleForm, label: Component, draft: PatternDefinition, initial: Char, allowAny: Boolean): Supplier<Char> {
		val values = symbols(draft, allowAny)
		if (initial.code == 0) values.addFirst(Character.valueOf(0.toChar()))
		val selected = if (values.contains(initial)) initial else values.first()
		val picker: Selector<Char> = form.choice<Char>(
			label,
			values,
			selected,
			Function { key: Char -> if (key.code == 0) RuleForm.tr("keep") else label(draft, key) },
		)
		return Supplier { picker.getValue()!! }
	}

	fun label(draft: PatternDefinition, symbol: Char): Component {
		val predicate = draft.predicates.get(symbol)
		if (predicate == null) return RuleForm.tr(if (symbol == '#') "air" else "any")
		val row = Component.literal("$symbol  ·  ")
		val ids = when (predicate.type) {
			"gtpm:block" -> CandidateBlocks.read(predicate.properties["ids"])
			"gtpm:block_state" -> CandidateBlocks.read(predicate.properties["block"])
			else -> ObjectList.of()
		}
		if (ids.isNotEmpty()) {
			for ((index, id) in ids.withIndex()) {
				if (index > 0) row.append(", ")
				val key = ResourceLocation.tryParse(id)
				if (key != null && BuiltInRegistries.BLOCK.containsKey(key)) {
					row.append(BuiltInRegistries.BLOCK.get(key).name)
				} else {
					row.append(id)
				}
			}
			return row
		}
		val value = PartRule.read(predicate)?.ability ?: argument(predicate)
		return row.append(value.ifEmpty { predicate.type })
	}

	private fun argument(predicate: PatternPredicateDefinition): String {
		if (predicate.properties.containsKey("ids")) return CandidateBlocks.read(predicate.properties["ids"]).joinToString(", ")
		for (field in ObjectList.of<String>("block", "tag", "abilities")) {
			(predicate.properties[field] as? String)?.let { return it }
		}
		return ""
	}

	private fun needsId(type: String): Boolean = type == "block" || type == "block_state" || type == "block_tag" ||
		type == "casing_part"

	private fun predicate(type: String, id: String): PatternPredicateDefinition {
		require(!(needsId(type) && id.isEmpty())) { RuleForm.tr("empty_id").string }
		val properties = when (type) {
			"block" -> Object2ObjectMaps.singleton<String, Any>(
				"ids",
				CandidateBlocks.encode(CandidateBlocks.parse(id)),
			)

			"block_tag" -> Object2ObjectMaps.singleton<String, Any>("tag", id)

			else -> Object2ObjectMaps.emptyMap<String, Any>()
		}
		return PatternPredicateDefinition("gtpm:" + type, "", properties, ObjectList.of<String>())
	}
}
