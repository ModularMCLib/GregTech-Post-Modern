package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.Function
import kotlin.Any
import kotlin.require

/** Ordered block alternatives shared by a block predicate and the casing of a part predicate. */
@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "toggle_candidate",
			source = "Add or remove a scanned block",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "从选区添加或移除候选方块")],
		), Variant(
			id = "candidate_tip",
			source = "Separate alternative block IDs with commas. Each state or tag takes one ID.",
			translations = [
				Translation(
					locale = MinecraftLocale.ZH_CN,
					text = "多个候选方块 ID 用逗号分隔。方块状态和标签只填一个 ID。",
				),
			],
		), Variant(
			id = "unknown_candidate",
			source = "Unknown candidate block %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "找不到候选方块 %s")],
		),
	],
)
internal object CandidateBlocks {
	fun read(encoded: Any?): ObjectList<String> {
		if (encoded is String) return ObjectList.of<String>(encoded)
		if (encoded !is ObjectList<*>) return ObjectList.of<String>()
		val result = ObjectArrayList<String>(encoded.size)
		for (value in encoded) {
			if (value !is String) return ObjectList.of<String>()
			result.add(value)
		}
		return result
	}

	fun encode(ids: ObjectList<String>): Any = if (ids.size == 1) ids.first() else ids

	fun parse(input: String): ObjectList<String> {
		val ids = ObjectLinkedOpenHashSet<String>()
		for (raw in input.split("[,，]".toRegex()).toTypedArray()) {
			val name = raw.trim()
			require(!name.isEmpty()) { RuleForm.tr("empty_id").string }
			val key = ResourceLocation.tryParse(name)
			require(!(key == null || !BuiltInRegistries.BLOCK.containsKey(key))) {
				RuleForm.tr(
					"unknown_candidate",
					name,
				).string
			}
			ids.add(key.toString())
		}
		return ObjectImmutableList<String>(ids)
	}

	fun show(form: RuleForm, scan: PatternDefinition, mode: Selector<String>, field: GTTextFieldElement) {
		field.style.tooltips(RuleForm.tr("id"), RuleForm.tr("candidate_tip"))
		val scanned = ObjectLinkedOpenHashSet<String>()
		for (predicate in scan.predicates.values) {
			val properties = predicate.properties
			(properties["block"] as? String ?: properties["ids"] as? String)?.let(scanned::add)
		}
		if (scanned.isEmpty()) return
		val ids = ObjectArrayList<String>(scanned)
		ids.addFirst("")
		val toggle: Selector<String> = form.select<String>(
			null,
			ids,
			"",
			Function { id: String ->
				if (id.isEmpty()) {
					RuleForm.tr("toggle_candidate")
				} else {
					BuiltInRegistries.BLOCK.get(
						ResourceLocation.parse(id),
					).name.copy().append("  ·  " + id)
				}
			},
		)
		form.visibleWhen(BooleanSupplier { mode.getValue() == "block" || mode.getValue() == "casing_part" })
		toggle.setOnValueChanged(
			Consumer { id: String? ->
				if (id!!.isEmpty()) return@Consumer
				toggle.setValue("", false)
				val current = ObjectLinkedOpenHashSet<String>()
				for (raw in field.getText().split("[,，]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()) {
					val name = raw.trim()
					if (name.isEmpty()) continue
					// Keep incomplete manual entries editable until Apply validates the whole list.
					val key = ResourceLocation.tryParse(name)
					current.add(if (key == null) name else key.toString())
				}
				if (!current.remove(id)) current.add(id)
				field.setText(current.joinToString(", "), true)
			},
		)
	}
}
