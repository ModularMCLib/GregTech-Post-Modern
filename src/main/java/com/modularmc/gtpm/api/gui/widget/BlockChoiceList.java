package com.modularmc.gtpm.api.gui.widget;

import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text;

/** Switches the existing sidebar between parameters, tier categories and candidates. */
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

    private final MultiblockOptions parameters;
    private final MultiblockOptions list = new MultiblockOptions();
    private final GTButtonElement edit;
    private final BiConsumer<String, ResourceLocation> select;
    private Object2ObjectMap<String, ObjectList<ResourceLocation>> choices = Object2ObjectMaps.emptyMap();
    private Object2ObjectMap<String, ResourceLocation> selections = Object2ObjectMaps.emptyMap();
    private @Nullable String group;
    private boolean open;
    private boolean interactive = true;
    private MultiblockLayout layout = MultiblockLayout.COMPACT;
    private int height;

    public BlockChoiceList(MultiblockOptions parameters, GTButtonElement edit,
                           BiConsumer<String, ResourceLocation> select) {
        this.parameters = parameters;
        this.edit = edit;
        this.select = select;
        list.getStyle().zIndex(1);
        edit.setOnClick(event -> {
            event.stopPropagation();
            if (open) {
                close();
            } else {
                show(true);
                navigate(null);
            }
        });
        close();
    }

    public MultiblockOptions view() {
        return list;
    }

    public void configure(MultiblockLayout layout, int height,
                          Object2ObjectMap<String, ObjectList<ResourceLocation>> choices,
                          Object2ObjectMap<String, ResourceLocation> selections) {
        this.choices = choices;
        this.selections = selections;
        this.height = height;
        this.layout = layout;
        parameters.finish(layout.sideX(), layout.top(), height);
        if (choices.isEmpty()) close();
        else if (open) rebuild();
    }

    public void setInteractive(boolean ready) {
        interactive = ready;
        if (open) list.interactive(ready);
    }

    public void close() {
        group = null;
        show(false);
    }

    public void copyNavigationFrom(BlockChoiceList previous) {
        if (!previous.open || choices.isEmpty()) {
            close();
            return;
        }
        show(true);
        navigate(previous.group);
    }

    private void show(boolean visible) {
        open = visible;
        var label = text(visible ? "close_blocks" : "edit");
        edit.setText(label);
        edit.getStyle().tooltips(label);
        selected(edit, visible);
        list.setDisplay(visible);
        parameters.setDisplay(!visible);
    }

    private void navigate(@Nullable String group) {
        this.group = group;
        list.verticalScroller.setNormalizedValue(0);
        rebuild();
    }

    private void rebuild() {
        list.begin(layout.sidebar(), layout.expanded());
        if (choices.size() == 1) group = choices.keySet().iterator().next();
        else if (group != null && !choices.containsKey(group)) group = null;
        if (group == null) {
            for (var entry : choices.object2ObjectEntrySet()) {
                var key = entry.getKey();
                var current = selections.getOrDefault(key, entry.getValue().getFirst());
                var name = category(key);
                var button = item(current, name, () -> navigate(key));
                button.getStyle().tooltips(name, BuiltInRegistries.BLOCK.get(current).getName());
            }
        } else {
            candidates(group);
        }
        list.finish(layout.sideX(), layout.top(), height);
        list.interactive(interactive);
    }

    private void candidates(String key) {
        var name = category(key);
        if (choices.size() == 1) list.caption(name);
        else list.row(Component.literal("< ").append(name), () -> navigate(null)).getStyle().tooltips(text("compact"),
                name);
        var values = choices.get(key);
        var current = selections.getOrDefault(key, values.getFirst());
        for (var id : values) {
            var block = BuiltInRegistries.BLOCK.get(id);
            var candidate = item(id, block.getName(), () -> {
                if (!id.equals(current)) select.accept(key, id);
            });
            selected(candidate, id.equals(current));
            candidate.getStyle().tooltips(block.getName(), Component.literal(id.toString()));
        }
    }

    private GTButtonElement item(ResourceLocation id, Component label, Runnable click) {
        var button = list.row(label, click);
        button.getLayout().paddingLeft(19).paddingRight(2);
        button.textStyle(style -> style.textAlignHorizontal(Horizontal.LEFT));
        var icon = new GTImageElement(1, 1, 14, 14,
                new ItemStackTexture(BuiltInRegistries.BLOCK.get(id).asItem().getDefaultInstance()));
        icon.setAllowHitTest(false);
        button.addChild(icon);
        return button;
    }

    private static Component category(String key) {
        return Component.translatableWithFallback("gtpm.multiblock.category." + key, key);
    }
}
