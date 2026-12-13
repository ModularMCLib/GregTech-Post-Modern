package com.modularmc.gtpm.api.gui.widget;

import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.BiConsumer;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text;

/** One tier selector shared by the 3D context menu and the explicit block button. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.category",
               value = {
                       @Variant(id = "borderless_lamps",
                                source = "Borderless lamps",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无框灯")),
                       @Variant(id = "cleanroom_filters",
                                source = "Cleanroom filters",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超净间过滤器")),
                       @Variant(id = "computer_casings",
                                source = "Computer casings",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "计算机机壳")),
                       @Variant(id = "computer_heat_vents",
                                source = "Computer heat vents",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "计算机散热组件")),
                       @Variant(id = "glass",
                                source = "Glass",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "玻璃")),
                       @Variant(id = "heating_coils",
                                source = "Heating coils",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "加热线圈")),
                       @Variant(id = "hermetic_casings",
                                source = "Hermetic casings",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "气密机械方块")),
                       @Variant(id = "lamps",
                                source = "Lamps",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "灯")),
                       @Variant(id = "machine_casings",
                                source = "Machine casings",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "机器外壳")),
                       @Variant(id = "machine_hulls",
                                source = "Machine hulls",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "机器方块")),
                       @Variant(id = "muffler_hatches",
                                source = "Muffler hatches",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "消声仓")),
                       @Variant(id = "power_substation_batteries",
                                source = "Substation batteries",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "变电站电池")),
                       @Variant(id = "rotor_holder",
                                source = "Rotor holders",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "转子座")),
               })
public final class BlockChoiceList {

    private final GTButtonElement button;
    private final BiConsumer<String, ResourceLocation> select;
    private Object2ObjectMap<String, ObjectList<ResourceLocation>> choices = Object2ObjectMaps.emptyMap();
    private Object2ObjectMap<String, ResourceLocation> selections = Object2ObjectMaps.emptyMap();

    public BlockChoiceList(ClientMultiblockPreviewElement preview, GTButtonElement button,
                           BiConsumer<String, ResourceLocation> select) {
        this.button = button;
        this.select = select;
        button.setOnClick(event -> {
            event.stopPropagation();
            preview.openActions(button, text("edit"), this::categories);
        });
    }

    public void configure(Object2ObjectMap<String, ObjectList<ResourceLocation>> choices,
                          Object2ObjectMap<String, ResourceLocation> selections) {
        this.choices = choices;
        this.selections = selections;
        button.setDisplay(!choices.isEmpty());
    }

    public void actions(PreviewMenu menu) {
        if (button.isActive() && !choices.isEmpty()) menu.more(text("edit"), this::categories);
    }

    private void categories(PreviewMenu menu) {
        if (choices.size() == 1) {
            candidates(menu, choices.keySet().iterator().next());
            return;
        }
        for (String key : choices.keySet()) menu.more(category(key), list -> candidates(list, key));
    }

    private void candidates(PreviewMenu menu, String key) {
        var values = choices.get(key);
        var current = selections.getOrDefault(key, values.getFirst());
        for (var id : values) {
            var name = BuiltInRegistries.BLOCK.get(id).getName();
            menu.item(name, id, id.equals(current), () -> {
                if (!id.equals(current)) select.accept(key, id);
            });
        }
    }

    private static Component category(String key) {
        return Component.translatableWithFallback("gtpm.multiblock.category." + key, key);
    }
}
