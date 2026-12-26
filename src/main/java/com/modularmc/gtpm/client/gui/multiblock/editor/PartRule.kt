package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.machine.multiblock.PartAbility
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.*

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "casing_part",
			source = "Block or part",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块或部件")],
		), Variant(
			id = "layer_amount",
			source = "Min / max per layer",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "每层最少 / 最多")],
		), Variant(
			id = "part_preview",
			source = "Preview count (0 for automatic)",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "预览数量（0 为自动）")],
		), Variant(
			id = "part_counts",
			source = "Check the per-layer and total limits.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请检查每层数量和总数上限。")],
		),
	],
)
@JvmRecord
internal data class PartRule(val ability: String, val casings: ObjectList<String>, val min: Int, val max: Int, val layerMin: Int, val layerMax: Int, val preview: Int) {
	fun predicate(): PatternPredicateDefinition {
		val fields = Object2ObjectLinkedOpenHashMap<String, Any>()
		fields.put("abilities", ability)
		if (min > 0) fields.put("minCount", min)
		if (max < LIMIT) fields.put("maxCount", max)
		if (layerMin > 0) fields.put("minCountByLayer", layerMin)
		if (layerMax < LIMIT) fields.put("maxCountByLayer", layerMax)
		if (preview > 0) fields.put("previewCount", preview)
		if (casings.isEmpty()) return PatternPredicateDefinition("gtpm:part", "", fields, ObjectList.of<String>())
		val block = Object2ObjectLinkedOpenHashMap<String, Any>()
		block.put("type", "gtpm:block")
		block.put("ids", CandidateBlocks.encode(casings))
		fields.put("type", "gtpm:part")
		return PatternPredicateDefinition(
			"gtpm:concatenated",
			"",
			Object2ObjectMaps.singleton<String, Any>(
				"predicates",
				ObjectList.of<Object2ObjectLinkedOpenHashMap<String, Any>>(block, fields),
			),
			ObjectList.of<String>(),
		)
	}

	companion object {
		private const val LIMIT = 65536

		fun read(rule: PatternPredicateDefinition): PartRule? {
			var casings = ObjectList.of<String>()
			var part: Object2ObjectMap<*, *> = rule.properties
			if (rule.type == "gtpm:concatenated") {
				val items = part["predicates"] as? ObjectList<*> ?: return null
				if (items.size != 2) return null
				val block = items.first() as? Object2ObjectMap<*, *> ?: return null
				val other = items.last() as? Object2ObjectMap<*, *> ?: return null
				if (block["type"] != "gtpm:block" || other["type"] != "gtpm:part") return null
				casings = CandidateBlocks.read(block.get("ids"))
				if (casings.isEmpty()) return null
				part = other
			} else if (rule.type != "gtpm:part") {
				return null
			}
			val ability = part["abilities"] as? String ?: return null
			return PartRule(
				ability,
				casings,
				count(part, "minCount", 0),
				count(part, "maxCount", LIMIT),
				count(part, "minCountByLayer", 0),
				count(part, "maxCountByLayer", LIMIT),
				count(part, "previewCount", 0),
			)
		}

		private fun count(values: Object2ObjectMap<*, *>, name: String, fallback: Int): Int = (values[name] as? Number)?.toInt() ?: fallback

		fun show(form: RuleForm, mode: Selector<String>, block: GTTextFieldElement, current: PartRule?): Supplier<PatternPredicateDefinition> {
			val abilities = ObjectArrayList<String>()
			for (ability in PartAbility.values()) {
				if (!ability.getAllBlocks().isEmpty()) abilities.add(ability.name)
			}
			val initial: PartRule? = if (current == null) {
				PartRule(
					abilities.first(),
					ObjectList.of<String>(),
					0,
					LIMIT,
					0,
					LIMIT,
					0,
				)
			} else {
				current
			}
			val visible = BooleanSupplier { mode.getValue() == "part" || mode.getValue() == "casing_part" }
			val part: Selector<String> = form.choice<String>(
				RuleForm.tr("part"),
				abilities,
				initial!!.ability,
				Function { id: String -> Component.translatableWithFallback("gtpm.multiblock.ability." + id, id) },
			)
			form.visibleWhen(visible)
			val total = form.bounds(RuleForm.tr("amount"), initial.min, initial.max, 0, LIMIT)
			form.visibleWhen(visible)
			val layer = form.bounds(RuleForm.tr("layer_amount"), initial.layerMin, initial.layerMax, 0, LIMIT)
			form.visibleWhen(visible)
			val preview = form.integerField(RuleForm.tr("part_preview"), initial.preview, 0, LIMIT)
			form.visibleWhen(visible)
			return Supplier {
				val ids =
					if (mode.getValue() == "casing_part") CandidateBlocks.parse(block.getText()) else ObjectList.of<String>()
				val counts = total.read(0, LIMIT)
				val slice = layer.read(0, LIMIT)
				require(!(slice[0] > counts[1] || (counts[0] > 0 && slice[1] == 0))) {
					RuleForm.tr("part_counts").string
				}
				PartRule(
					part.getValue()!!,
					ids,
					counts[0],
					counts[1],
					slice[0],
					slice[1],
					RuleForm.integer(preview, 0, counts[1]),
				).predicate()
			}
		}
	}
}
