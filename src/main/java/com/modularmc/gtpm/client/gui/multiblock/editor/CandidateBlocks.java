package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

/** Ordered block alternatives shared by a block predicate and the casing of a part predicate. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "toggle_candidate",
                                source = "Add or remove a scanned block",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "从选区添加或移除候选方块")),
                       @Variant(id = "candidate_tip",
                                source = "Separate alternative block IDs with commas. Each state or tag takes one ID.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "多个候选方块 ID 用逗号分隔。方块状态和标签只填一个 ID。")),
                       @Variant(id = "unknown_candidate",
                                source = "Unknown candidate block %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "找不到候选方块 %s")),
               })
final class CandidateBlocks {

    private CandidateBlocks() {}

    static ObjectList<String> read(@Nullable Object encoded) {
        if (encoded instanceof String id) return ObjectList.of(id);
        if (!(encoded instanceof ObjectList<?> values)) return ObjectList.of();
        var result = new ObjectArrayList<String>(values.size());
        for (var value : values) {
            if (!(value instanceof String id)) return ObjectList.of();
            result.add(id);
        }
        return result;
    }

    static Object encode(ObjectList<String> ids) {
        return ids.size() == 1 ? ids.getFirst() : ids;
    }

    static ObjectList<String> parse(String input) {
        var ids = new ObjectLinkedOpenHashSet<String>();
        for (String raw : input.split("[,，]", -1)) {
            String name = raw.strip();
            if (name.isEmpty()) throw new IllegalArgumentException(tr("empty_id").getString());
            var key = ResourceLocation.tryParse(name);
            if (key == null || !BuiltInRegistries.BLOCK.containsKey(key))
                throw new IllegalArgumentException(tr("unknown_candidate", name).getString());
            ids.add(key.toString());
        }
        return new ObjectImmutableList<>(ids);
    }

    static void show(RuleForm form, PatternDefinition scan, Selector<String> mode, GTTextFieldElement field) {
        field.getStyle().tooltips(tr("id"), tr("candidate_tip"));
        var scanned = new ObjectLinkedOpenHashSet<String>();
        for (var predicate : scan.getPredicates().values()) {
            var properties = predicate.getProperties();
            if (properties.get("block") instanceof String id) scanned.add(id);
            else if (properties.get("ids") instanceof String id) scanned.add(id);
        }
        if (scanned.isEmpty()) return;
        var ids = new ObjectArrayList<>(scanned);
        ids.addFirst("");
        var toggle = form.select(null, ids, "", id -> id.isEmpty() ? tr("toggle_candidate") :
                BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).getName().copy().append("  ·  " + id));
        form.visibleWhen(() -> mode.getValue().equals("block") || mode.getValue().equals("casing_part"));
        toggle.setOnValueChanged(id -> {
            if (id.isEmpty()) return;
            toggle.setValue("", false);
            var current = new ObjectLinkedOpenHashSet<String>();
            for (String raw : field.getText().split("[,，]")) {
                String name = raw.strip();
                if (name.isEmpty()) continue;
                // Keep incomplete manual entries editable until Apply validates the whole list.
                var key = ResourceLocation.tryParse(name);
                current.add(key == null ? name : key.toString());
            }
            if (!current.remove(id)) current.add(id);
            field.setText(String.join(", ", current), true);
        });
    }
}
