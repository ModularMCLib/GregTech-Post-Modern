package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "casing_part",
                                source = "Block or part",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块或部件")),
                       @Variant(id = "layer_amount",
                                source = "Min / max per layer",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每层最少 / 最多")),
                       @Variant(id = "part_preview",
                                source = "Preview count (0 for automatic)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "预览数量（0 为自动）")),
                       @Variant(id = "part_counts",
                                source = "Check the per-layer and total limits.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请检查每层数量和总数上限。")),
               })
record PartRule(String ability, ObjectList<String> casings, int min, int max, int layerMin, int layerMax, int preview) {

    private static final int LIMIT = 65536;

    static @Nullable PartRule read(PatternPredicateDefinition rule) {
        ObjectList<String> casings = ObjectList.of();
        Object2ObjectMap<?, ?> part = rule.getProperties();
        if (rule.getType().equals("gtpm:concatenated")) {
            if (!(part.get("predicates") instanceof ObjectList<?> items) || items.size() != 2 ||
                    !(items.getFirst() instanceof Object2ObjectMap<?, ?> block) ||
                    !"gtpm:block".equals(block.get("type")) ||
                    !(items.getLast() instanceof Object2ObjectMap<?, ?> other) ||
                    !"gtpm:part".equals(other.get("type")))
                return null;
            casings = CandidateBlocks.read(block.get("ids"));
            if (casings.isEmpty()) return null;
            part = other;
        } else if (!rule.getType().equals("gtpm:part")) return null;
        if (!(part.get("abilities") instanceof String ability)) return null;
        return new PartRule(ability, casings, count(part, "minCount", 0), count(part, "maxCount", LIMIT),
                count(part, "minCountByLayer", 0), count(part, "maxCountByLayer", LIMIT),
                count(part, "previewCount", 0));
    }

    private static int count(Object2ObjectMap<?, ?> values, String name, int fallback) {
        return values.get(name) instanceof Number value ? value.intValue() : fallback;
    }

    static Supplier<PatternPredicateDefinition> show(RuleForm form, Selector<String> mode, GTTextFieldElement block,
                                                     @Nullable PartRule current) {
        var abilities = new ObjectArrayList<String>();
        for (var ability : PartAbility.values()) {
            if (!ability.getAllBlocks().isEmpty()) abilities.add(ability.getName());
        }
        var initial = current == null ? new PartRule(abilities.getFirst(), ObjectList.of(), 0, LIMIT, 0, LIMIT, 0) :
                current;
        BooleanSupplier visible = () -> mode.getValue().equals("part") || mode.getValue().equals("casing_part");
        var part = form.choice(tr("part"), abilities, initial.ability,
                id -> Component.translatableWithFallback("gtpm.multiblock.ability." + id, id));
        form.visibleWhen(visible);
        var total = form.bounds(tr("amount"), initial.min, initial.max);
        form.visibleWhen(visible);
        var layer = form.bounds(tr("layer_amount"), initial.layerMin, initial.layerMax);
        form.visibleWhen(visible);
        var preview = form.field(tr("part_preview"), Integer.toString(initial.preview));
        form.visibleWhen(visible);
        return () -> {
            ObjectList<String> ids = mode.getValue().equals("casing_part") ?
                    CandidateBlocks.parse(block.getText()) : ObjectList.of();
            int[] counts = total.read(0, LIMIT);
            int[] slice = layer.read(0, LIMIT);
            if (slice[0] > counts[1] || counts[0] > 0 && slice[1] == 0)
                throw new IllegalArgumentException(tr("part_counts").getString());
            return new PartRule(part.getValue(), ids, counts[0], counts[1], slice[0], slice[1],
                    RuleForm.integer(preview, 0, counts[1])).predicate();
        };
    }

    PatternPredicateDefinition predicate() {
        var fields = new Object2ObjectLinkedOpenHashMap<String, Object>();
        fields.put("abilities", ability);
        if (min > 0) fields.put("minCount", min);
        if (max < LIMIT) fields.put("maxCount", max);
        if (layerMin > 0) fields.put("minCountByLayer", layerMin);
        if (layerMax < LIMIT) fields.put("maxCountByLayer", layerMax);
        if (preview > 0) fields.put("previewCount", preview);
        if (casings.isEmpty()) return new PatternPredicateDefinition("gtpm:part", "", fields, ObjectList.of());
        var block = new Object2ObjectLinkedOpenHashMap<String, Object>();
        block.put("type", "gtpm:block");
        block.put("ids", CandidateBlocks.encode(casings));
        fields.put("type", "gtpm:part");
        return new PatternPredicateDefinition("gtpm:concatenated", "",
                Object2ObjectMaps.singleton("predicates", ObjectList.of(block, fields)), ObjectList.of());
    }
}
