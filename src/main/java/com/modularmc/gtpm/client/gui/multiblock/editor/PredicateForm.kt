package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.edit
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.predicate

import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Consumer
import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object PredicateForm {
	@field:EnUS("Symbol · all matching cells")
	@field:ZhCN("符号 · 所有同符号方块")
	private const val SYMBOL = "symbol"

	@field:EnUS("Match by")
	@field:ZhCN("匹配方式")
	private const val TEST = "test"

	@field:EnUS("Block")
	@field:ZhCN("方块")
	private const val BLOCK = "block"

	@field:EnUS("Original scan")
	@field:ZhCN("扫描时的方块状态")
	private const val SCANNED = "scanned"

	@field:EnUS("Block tag")
	@field:ZhCN("方块标签")
	private const val BLOCK_TAG = "block_tag"

	@field:EnUS("Part ability")
	@field:ZhCN("部件能力")
	private const val PART = "part"

	@field:EnUS("Heating coil")
	@field:ZhCN("加热线圈")
	private const val COIL = "coil"

	@field:EnUS("Must be air")
	@field:ZhCN("必须空气")
	private const val AIR = "air"

	@field:EnUS("Any (including air)")
	@field:ZhCN("任意（含空气）")
	private const val ANY = "any"

	@field:EnUS("Block or tag ID")
	@field:ZhCN("方块或标签 ID")
	private const val ID = "id"

	@field:EnUS("Fact names (comma-separated)")
	@field:ZhCN("事实标签（用逗号分隔）")
	private const val FACTS = "facts"

	@field:EnUS("Keep current rule")
	@field:ZhCN("保留当前规则")
	private const val KEEP = "keep"

	@field:EnUS("Selected symbol")
	@field:ZhCN("选中的符号")
	private const val SELECTED_SYMBOL = "selected_symbol"

	@field:EnUS("Apply to")
	@field:ZhCN("作用范围")
	private const val APPLY_TO = "apply_to"

	@field:EnUS("Template cell · %s, %s, %s")
	@field:ZhCN("模板此格 · %s, %s, %s")
	private const val CELL = "cell"

	@field:EnUS("All cells marked %s")
	@field:ZhCN("所有标为 %s 的位置")
	private const val ALL_CELLS = "all_cells"

	@field:EnUS("W / H / D relative to the controller. Repeated instances share this cell.")
	@field:ZhCN("坐标为相对主机的宽 / 高 / 深。重复段和链式模块中的同一模板格会一起改变。")
	private const val TEMPLATE_TIP = "template_tip"

	@field:EnUS("%s cells · start from %s")
	@field:ZhCN("批量编辑 %s 格 · 以 %s 为准")
	private const val BATCH = "batch"

	fun show(form: RuleForm, source: PatternDefinition, draft: PatternDefinition, selected: Char, picked: ObjectList<PatternLayoutCell>, select: Consumer<Char>): Supplier<PatternDefinition> {
		val symbols = symbols(draft, true)
		val token = if (selected in symbols) selected else symbols.first()
		val current = predicate(draft, token)
		val sourceLabel = if (token == ' ' || token == '#') label(draft, token) else Component.literal(token.toString())
		val group = picked.size > 1
		if (group) {
			form.notice(RuleForm.tr(BATCH, picked.size, sourceLabel))
		} else {
			val title = RuleForm.tr(if (picked.isEmpty()) SYMBOL else SELECTED_SYMBOL)
			val picker = form.select(title, symbols, token) { label(draft, it) }
			picker.setOnValueChanged { key ->
				picker.setValue(token, false)
				select.accept(checkNotNull(key))
			}
		}
		val scope = picked.singleOrNull()?.let { (val width, val height, val depth) ->
			form.choice(RuleForm.tr(APPLY_TO), ObjectList.of(true, false), true) { single ->
				if (single) RuleForm.tr(CELL, width, height, depth) else RuleForm.tr(ALL_CELLS, sourceLabel)
			}
		}
		scope?.style?.tooltips(RuleForm.tr(TEMPLATE_TIP))
		val part = PartRule.read(current)
		val modes = ObjectArrayList.of(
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
		var type = if (part != null && part.casings.isNotEmpty()) "casing_part" else current.type.substringAfter(':')
		if (type !in modes || (type == PART && part == null)) {
			type = KEEP
			modes.addFirst(type)
		}
		val mode = form.choice(RuleForm.tr(TEST), modes, type) { RuleForm.tr(it) }
		val id = form.field(RuleForm.tr(ID), part?.casings?.joinToString(", ") ?: argument(current))
		form.visibleWhen { needsId(checkNotNull(mode.value)) || mode.value == KEEP }
		id.setActive(needsId(type))
		mode.setOnValueChanged { id.setActive(needsId(it)) }
		CandidateBlocks.show(form, source, mode, id)
		val facts = form.field(RuleForm.tr(FACTS), current.facts.joinToString(", "))
		val partFields = PartRule.show(form, mode, id, part)
		val state = BlockStateFields(form, current, mode, id)
		return Supplier {
			val aliases = facts.text.splitToSequence(',').map(String::trim).filter(String::isNotEmpty).distinct().toCollection(ObjectArrayList())
			val value = when (val chosen = checkNotNull(mode.value)) {
				SCANNED -> predicate(source, token)
				KEEP -> current
				PART, "casing_part" -> partFields.get()
				"block_state" -> state.predicate()
				else -> predicate(chosen, id.text.trim())
			}
			val edited = value.copy(name = current.name, facts = aliases)
			if (!group && edited == current) return@Supplier draft
			edit(draft, token, edited, if (scope != null && !checkNotNull(scope.value)) ObjectList.of() else picked)
		}
	}

	private fun symbols(draft: PatternDefinition, allowAny: Boolean): ObjectArrayList<Char> {
		val values = ObjectArrayList(draft.predicates.keys)
		if (allowAny) values.add(' ')
		values.add('#')
		return values
	}

	fun symbol(form: RuleForm, label: Component, draft: PatternDefinition, initial: Char, allowAny: Boolean): Supplier<Char> {
		val values = symbols(draft, allowAny)
		if (initial.code == 0) values.addFirst(initial)
		val selected = if (initial in values) initial else values.first()
		val picker = form.choice(label, values, selected) { key ->
			if (key.code == 0) RuleForm.tr(KEEP) else label(draft, key)
		}
		return Supplier { checkNotNull(picker.value) }
	}

	fun label(draft: PatternDefinition, symbol: Char): Component {
		val predicate = draft.predicates[symbol] ?: return RuleForm.tr(if (symbol == '#') AIR else ANY)
		val row = Component.literal("$symbol  ·  ")
		val ids = when (predicate.type) {
			"gtpm:block" -> CandidateBlocks.read(predicate.properties["ids"])
			"gtpm:block_state" -> CandidateBlocks.read(predicate.properties[BLOCK])
			else -> ObjectList.of()
		}
		if (ids.isNotEmpty()) {
			for ([index, id] in ids.withIndex()) {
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
		for (field in ObjectList.of(BLOCK, "tag", "abilities")) {
			(predicate.properties[field] as? String)?.let { return it }
		}
		return ""
	}

	private fun needsId(type: String): Boolean = type == BLOCK || type == "block_state" || type == BLOCK_TAG ||
		type == "casing_part"

	@field:EnUS("Enter an ID for this rule.")
	@field:ZhCN("请填写该规则所需的 ID。")
	private const val EMPTY_ID = "empty_id"

	private fun predicate(type: String, id: String): PatternPredicateDefinition {
		require(!(needsId(type) && id.isEmpty())) { RuleForm.tr(EMPTY_ID).string }
		val properties = when (type) {
			BLOCK -> Object2ObjectMaps.singleton("ids", CandidateBlocks.encode(CandidateBlocks.parse(id)))
			BLOCK_TAG -> Object2ObjectMaps.singleton<String, Any>("tag", id)
			else -> Object2ObjectMaps.emptyMap()
		}
		return PatternPredicateDefinition("gtpm:$type", "", properties, ObjectList.of())
	}
}
