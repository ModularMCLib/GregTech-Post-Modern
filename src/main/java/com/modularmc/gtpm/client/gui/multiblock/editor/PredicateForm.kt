package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.edit
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.predicate

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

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

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object PredicateForm {
	@field:Trans(source = "Symbol · all matching cells", translations = [Translation(MinecraftLocale.ZH_CN, "符号 · 所有同符号方块")])
	private const val SYMBOL = "symbol"

	@field:Trans(source = "Match by", translations = [Translation(MinecraftLocale.ZH_CN, "匹配方式")])
	private const val TEST = "test"

	@field:Trans(source = "Block", translations = [Translation(MinecraftLocale.ZH_CN, "方块")])
	private const val BLOCK = "block"

	@field:Trans(source = "Original scan", translations = [Translation(MinecraftLocale.ZH_CN, "扫描时的方块状态")])
	private const val SCANNED = "scanned"

	@field:Trans(source = "Block tag", translations = [Translation(MinecraftLocale.ZH_CN, "方块标签")])
	private const val BLOCK_TAG = "block_tag"

	@field:Trans(source = "Part ability", translations = [Translation(MinecraftLocale.ZH_CN, "部件能力")])
	private const val PART = "part"

	@field:Trans(source = "Heating coil", translations = [Translation(MinecraftLocale.ZH_CN, "加热线圈")])
	private const val COIL = "coil"

	@field:Trans(source = "Must be air", translations = [Translation(MinecraftLocale.ZH_CN, "必须空气")])
	private const val AIR = "air"

	@field:Trans(source = "Any (including air)", translations = [Translation(MinecraftLocale.ZH_CN, "任意（含空气）")])
	private const val ANY = "any"

	@field:Trans(source = "Block or tag ID", translations = [Translation(MinecraftLocale.ZH_CN, "方块或标签 ID")])
	private const val ID = "id"

	@field:Trans(source = "Fact names (comma-separated)", translations = [Translation(MinecraftLocale.ZH_CN, "事实标签（用逗号分隔）")])
	private const val FACTS = "facts"

	@field:Trans(source = "Keep current rule", translations = [Translation(MinecraftLocale.ZH_CN, "保留当前规则")])
	private const val KEEP = "keep"

	@field:Trans(source = "Selected symbol", translations = [Translation(MinecraftLocale.ZH_CN, "选中的符号")])
	private const val SELECTED_SYMBOL = "selected_symbol"

	@field:Trans(source = "Apply to", translations = [Translation(MinecraftLocale.ZH_CN, "作用范围")])
	private const val APPLY_TO = "apply_to"

	@field:Trans(source = "Template cell · %s, %s, %s", translations = [Translation(MinecraftLocale.ZH_CN, "模板此格 · %s, %s, %s")])
	private const val CELL = "cell"

	@field:Trans(source = "All cells marked %s", translations = [Translation(MinecraftLocale.ZH_CN, "所有标为 %s 的位置")])
	private const val ALL_CELLS = "all_cells"

	@field:Trans(source = "W / H / D relative to the controller. Repeated instances share this cell.", translations = [Translation(MinecraftLocale.ZH_CN, "坐标为相对主机的宽 / 高 / 深。重复段和链式模块中的同一模板格会一起改变。")])
	private const val TEMPLATE_TIP = "template_tip"

	@field:Trans(source = "%s cells · start from %s", translations = [Translation(MinecraftLocale.ZH_CN, "批量编辑 %s 格 · 以 %s 为准")])
	private const val BATCH = "batch"

	fun show(form: RuleForm, source: PatternDefinition, draft: PatternDefinition, selected: Char, picked: ObjectList<PatternLayoutCell>, select: Consumer<Char>): Supplier<PatternDefinition> {
		val symbols = symbols(draft, true)
		val token = if (symbols.contains(selected)) selected else symbols.first()
		val current = predicate(draft, token)
		val sourceLabel =
			if (token == ' ' || token == '#') label(draft, token) else Component.literal(Character.toString(token))
		val group = picked.size > 1
		if (group) {
			form.notice(RuleForm.tr(BATCH, picked.size, sourceLabel))
		} else {
			val picker: Selector<Char> = form.select<Char>(
				RuleForm.tr(if (picked.isEmpty()) SYMBOL else SELECTED_SYMBOL),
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
				RuleForm.tr(APPLY_TO),
				ObjectList.of<Boolean>(true, false),
				true,
				Function { single: Boolean ->
					if (single) {
						RuleForm.tr(
							CELL,
							picked.first().width,
							picked.first().height,
							picked.first().depth,
						)
					} else {
						RuleForm.tr(ALL_CELLS, sourceLabel)
					}
				},
			)
		}
		if (scope != null) scope.style.tooltips(RuleForm.tr(TEMPLATE_TIP))
		val part: PartRule? = PartRule.read(current)
		val modes = ObjectArrayList.of<String>(
			BLOCK,
			"block_state",
			BLOCK_TAG,
			PART,
			"casing_part",
			COIL,
			AIR,
			ANY,
		)
		// Only named scan symbols have an original block state. A reserved void can have several origins.
		if (!group && source.predicates.containsKey(token)) modes.add(SCANNED)
		var type: String = current.type.substring(current.type.indexOf(':') + 1)
		if (part != null && !part.casings.isEmpty()) type = "casing_part"
		if (!modes.contains(type) || (type == PART && part == null)) {
			type = KEEP
			modes.addFirst(type)
		}
		val mode: Selector<String> = form.choice<String>(
			RuleForm.tr(TEST),
			modes,
			type,
			Function { key: String -> RuleForm.tr(key) },
		)
		val id = form.field(
			RuleForm.tr(ID),
			if (part == null) argument(current) else part.casings.joinToString(", "),
		)
		form.visibleWhen(BooleanSupplier { PredicateForm.needsId(mode.getValue()!!) || mode.getValue() == KEEP })
		id.setActive(needsId(type))
		mode.setOnValueChanged(Consumer { value: String -> id.setActive(PredicateForm.needsId(value)) })
		CandidateBlocks.show(form, source, mode, id)
		val facts = form.field(RuleForm.tr(FACTS), current.facts.joinToString(", "))
		val partFields: Supplier<PatternPredicateDefinition> = PartRule.show(form, mode, id, part)
		val state = BlockStateFields(form, current, mode, id)
		return Supplier {
			val aliases = facts.text.splitToSequence(',').map(String::trim).filter(String::isNotEmpty).distinct().toCollection(ObjectArrayList())
			val value = when (val chosen = checkNotNull(mode.value)) {
				SCANNED -> DraftPalette.predicate(source, token)
				KEEP -> current
				PART, "casing_part" -> partFields.get()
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
			Function { key: Char -> if (key.code == 0) RuleForm.tr(KEEP) else label(draft, key) },
		)
		return Supplier { picker.getValue()!! }
	}

	fun label(draft: PatternDefinition, symbol: Char): Component {
		val predicate = draft.predicates.get(symbol)
		if (predicate == null) return RuleForm.tr(if (symbol == '#') AIR else ANY)
		val row = Component.literal("$symbol  ·  ")
		val ids = when (predicate.type) {
			"gtpm:block" -> CandidateBlocks.read(predicate.properties["ids"])
			"gtpm:block_state" -> CandidateBlocks.read(predicate.properties[BLOCK])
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
		for (field in ObjectList.of<String>(BLOCK, "tag", "abilities")) {
			(predicate.properties[field] as? String)?.let { return it }
		}
		return ""
	}

	private fun needsId(type: String): Boolean = type == BLOCK || type == "block_state" || type == BLOCK_TAG ||
		type == "casing_part"

	@field:Trans(source = "Enter an ID for this rule.", translations = [Translation(MinecraftLocale.ZH_CN, "请填写该规则所需的 ID。")])
	private const val EMPTY_ID = "empty_id"

	private fun predicate(type: String, id: String): PatternPredicateDefinition {
		require(!(needsId(type) && id.isEmpty())) { RuleForm.tr(EMPTY_ID).string }
		val properties = when (type) {
			BLOCK -> Object2ObjectMaps.singleton<String, Any>(
				"ids",
				CandidateBlocks.encode(CandidateBlocks.parse(id)),
			)

			BLOCK_TAG -> Object2ObjectMaps.singleton<String, Any>("tag", id)

			else -> Object2ObjectMaps.emptyMap<String, Any>()
		}
		return PatternPredicateDefinition("gtpm:" + type, "", properties, ObjectList.of<String>())
	}
}
