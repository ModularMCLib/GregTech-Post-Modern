package com.modularmc.gtpm.api.gui.widget

import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectList
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import java.util.function.BiConsumer

/** One tier selector shared by the 3D context menu and the explicit block button.  */
@TransVariants(
    keyPrefix = "gtpm.multiblock.category",
    value = [Variant(
        id = "borderless_lamps",
        source = "Borderless lamps",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无框灯")]
    ), Variant(
        id = "cleanroom_filters",
        source = "Cleanroom filters",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "超净间过滤器")]
    ), Variant(
        id = "computer_casings",
        source = "Computer casings",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "计算机机壳")]
    ), Variant(
        id = "computer_heat_vents",
        source = "Computer heat vents",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "计算机散热组件")]
    ), Variant(
        id = "glass",
        source = "Glass",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "玻璃")]
    ), Variant(
        id = "heating_coils",
        source = "Heating coils",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "加热线圈")]
    ), Variant(
        id = "hermetic_casings",
        source = "Hermetic casings",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "气密机械方块")]
    ), Variant(
        id = "lamps",
        source = "Lamps",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "灯")]
    ), Variant(
        id = "machine_casings",
        source = "Machine casings",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "机器外壳")]
    ), Variant(
        id = "machine_hulls",
        source = "Machine hulls",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "机器方块")]
    ), Variant(
        id = "muffler_hatches",
        source = "Muffler hatches",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "消声仓")]
    ), Variant(
        id = "power_substation_batteries",
        source = "Substation batteries",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "变电站电池")]
    ), Variant(
        id = "rotor_holder",
        source = "Rotor holders",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "转子座")]
    )]
)
class BlockChoiceList(
    preview: ClientMultiblockPreviewElement, private val button: GTButtonElement,
    private val select: BiConsumer<String, ResourceLocation>
) {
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

    fun configure(
        choices: Object2ObjectMap<String, ObjectList<ResourceLocation>>,
        selections: Object2ObjectMap<String, ResourceLocation>
    ) {
        this.choices = choices
        this.selections = selections
        button.setDisplay(!choices.isEmpty())
    }

    fun actions(menu: PreviewMenu) {
        if (button.isActive && choices.isNotEmpty()) menu.more(text("edit"), ::categories)
    }

    private fun categories(menu: PreviewMenu) {
        if (choices.size == 1) candidates(menu, choices.keys.first())
        else for (key in choices.keys) menu.more(category(key)) { candidates(it, key) }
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
        private fun category(key: String): Component {
            return Component.translatableWithFallback("gtpm.multiblock.category." + key, key)
        }
    }
}
