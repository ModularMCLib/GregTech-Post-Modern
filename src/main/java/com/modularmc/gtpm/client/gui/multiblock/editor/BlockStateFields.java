package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.Property;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

/** Only expose values from the selected block's state definition. An empty selection leaves the property free. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "block_state",
                                source = "Block state",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块状态")),
                       @Variant(id = "any_value",
                                source = "Any value",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "不限")),
                       @Variant(id = "missing_block",
                                source = "Unknown block ID",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "未找到该方块 ID")),
                       @Variant(id = "no_properties",
                                source = "No state properties",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "该方块没有可选状态")),
               })
final class BlockStateFields {

    private final Object2ObjectMap<String, Selector<String>> fields = new Object2ObjectLinkedOpenHashMap<>();
    private @Nullable ResourceLocation block;

    BlockStateFields(RuleForm form, PatternPredicateDefinition current, Selector<String> mode, GTTextFieldElement id) {
        var redraw = form.tail(() -> {
            fields.clear();
            if (!"block_state".equals(mode.getValue())) return;
            var key = ResourceLocation.tryParse(id.getText().strip());
            if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) {
                block = null;
                form.notice(tr("missing_block"));
                return;
            }
            block = key;
            var state = BuiltInRegistries.BLOCK.get(key).getStateDefinition();
            if (state.getProperties().isEmpty()) form.notice(tr("no_properties"));
            var values = key.toString().equals(current.getProperties().get("block")) ?
                    current.getProperties().get("properties") : null;
            for (var property : state.getProperties()) {
                var name = property.getName();
                var selected = values instanceof Object2ObjectMap<?, ?> original ? original.get(name) : null;
                fields.put(name, form.choice(Component.literal(name), names(property),
                        selected instanceof String value ? value : "",
                        value -> value.isEmpty() ? tr("any_value") : Component.literal(value)));
            }
        });
        mode.setOnValueChanged(value -> redraw.run());
        id.setTextResponder(text -> {
            if ("block_state".equals(mode.getValue())) redraw.run();
        });
    }

    private static <T extends Comparable<T>> ObjectList<String> names(Property<T> property) {
        var result = new ObjectArrayList<String>(property.getPossibleValues().size() + 1);
        result.add("");
        for (var value : property.getPossibleValues()) result.add(property.getName(value));
        return result;
    }

    PatternPredicateDefinition predicate() {
        if (block == null) throw new IllegalArgumentException(tr("missing_block").getString());
        var properties = new Object2ObjectLinkedOpenHashMap<String, String>();
        for (var entry : fields.object2ObjectEntrySet()) {
            String value = entry.getValue().getValue();
            if (!value.isEmpty()) properties.put(entry.getKey(), value);
        }
        var data = new Object2ObjectLinkedOpenHashMap<String, Object>();
        data.put("block", block.toString());
        data.put("properties", properties);
        return new PatternPredicateDefinition("gtpm:block_state", "", data, ObjectList.of());
    }
}
