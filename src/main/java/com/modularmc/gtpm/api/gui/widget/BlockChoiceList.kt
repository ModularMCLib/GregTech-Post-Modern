package com.modularmc.gtpm.api.gui.widget

import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BiConsumer

/** One tier selector shared by the 3D context menu and the explicit block button.  */
class BlockChoiceList(preview: ClientMultiblockPreviewElement, private val button: GTButtonElement, private val select: BiConsumer<String, ResourceLocation>) {
	private var choices: Object2ObjectMap<String, ObjectList<ResourceLocation>> =
		Object2ObjectMaps.emptyMap<String, ObjectList<ResourceLocation>>()
	private var selections: Object2ObjectMap<String, ResourceLocation> =
		Object2ObjectMaps.emptyMap<String, ResourceLocation>()

	init {
		button.setOnClick { event ->
			event.stopPropagation()
			preview.openActions(button, text("edit"), ::categories)
		}
	}

	fun configure(choices: Object2ObjectMap<String, ObjectList<ResourceLocation>>, selections: Object2ObjectMap<String, ResourceLocation>) {
		this.choices = choices
		this.selections = selections
		button.setDisplay(!choices.isEmpty())
	}

	fun actions(menu: PreviewMenu) {
		if (button.isActive && choices.isNotEmpty()) menu.more(text("edit"), ::categories)
	}

	private fun categories(menu: PreviewMenu) {
		if (choices.size == 1) {
			candidates(menu, choices.keys.first())
		} else {
			for (key in choices.keys) menu.more(category(key)) { candidates(it, key) }
		}
	}

	private fun candidates(menu: PreviewMenu, key: String) {
		val values = choices.getValue(key)
		val current = selections[key] ?: values.first()
		for (id in values) {
			menu.item(BuiltInRegistries.BLOCK.get(id).name, id, id == current) {
				if (id != current) select.accept(key, id)
			}
		}
	}

	companion object {
		private fun category(key: String): Component = Component.translatableWithFallback("gtpm.multiblock.category." + key, key)
	}
}
