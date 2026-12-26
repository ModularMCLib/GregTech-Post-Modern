package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.state.properties.Property

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Consumer
import java.util.function.Function

/** Only expose values from the selected block's state definition. An empty selection leaves the property free. */
internal class BlockStateFields(form: RuleForm, current: PatternPredicateDefinition, mode: Selector<String>, id: GTTextFieldElement) {
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant(
				id = "block_state",
				source = "Block state",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块状态")],
			), Variant(
				id = "any_value",
				source = "Any value",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "不限")],
			), Variant(
				id = "missing_block",
				source = "Unknown block ID",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "未找到该方块 ID")],
			), Variant(
				id = "no_properties",
				source = "No state properties",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "该方块没有可选状态")],
			),
		],
	)
	private val fields: Object2ObjectMap<String, Selector<String>> =
		Object2ObjectLinkedOpenHashMap<String, Selector<String>>()
	private var block: ResourceLocation? = null

	init {
		val redraw = form.tail(
			Runnable {
				fields.clear()
				if ("block_state" != mode.getValue()) return@Runnable
				val key = ResourceLocation.tryParse(id.getText().trim())
				if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) {
					block = null
					form.notice(RuleForm.tr("missing_block"))
					return@Runnable
				}
				block = key
				val state = BuiltInRegistries.BLOCK.get(key).getStateDefinition()
				if (state.getProperties().isEmpty()) form.notice(RuleForm.tr("no_properties"))
				val values =
					if (key.toString() == current.properties.get("block")) current.properties.get("properties") else null
				for (property in state.getProperties()) {
					val name = property.name
					val selected = if (values is Object2ObjectMap<*, *>) values.get(name) else null
					fields.put(
						name,
						form.choice<String>(
							Component.literal(name),
							Companion.names(property),
							if (selected is String) selected else "",
							Function { value: String ->
								if (value.isEmpty()) {
									RuleForm.tr("any_value")
								} else {
									Component.literal(
										value,
									)
								}
							},
						),
					)
				}
			},
		)
		mode.setOnValueChanged(Consumer { value: String? -> redraw.run() })
		id.setTextResponder(
			Consumer { text: String? ->
				if ("block_state" == mode.getValue()) redraw.run()
			},
		)
	}

	fun predicate(): PatternPredicateDefinition {
		requireNotNull(block) { RuleForm.tr("missing_block").string }
		val properties = Object2ObjectLinkedOpenHashMap<String, String>()
		for (entry in fields.object2ObjectEntrySet()) {
			val value = entry.value.getValue()
			if (!value!!.isEmpty()) properties.put(entry.key, value)
		}
		val data = Object2ObjectLinkedOpenHashMap<String, Any>()
		data.put("block", block.toString())
		data.put("properties", properties)
		return PatternPredicateDefinition("gtpm:block_state", "", data, ObjectList.of<String>())
	}

	companion object {
		private fun <T : Comparable<T>> names(property: Property<T>): ObjectList<String> {
			val result = ObjectArrayList<String>(property.getPossibleValues().size + 1)
			result.add("")
			for (value in property.getPossibleValues()) result.add(property.getName(value))
			return result
		}
	}
}
