package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Argument.Constant;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Repeat;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Repeat.Count;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Repeat.Count.Dimension;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.*;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "repeat",
                                source = "Repeat",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重复")),
                       @Variant(id = "section",
                                source = "Section · W × H × D",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "区段 · 宽 × 高 × 深")),
                       @Variant(id = "axis",
                                source = "Repeat axis",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重复轴")),
                       @Variant(id = "height",
                                source = "Height · bottom to top",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "高度 · 自下向上")),
                       @Variant(id = "depth",
                                source = "Depth · back to front",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "深度 · 从后向前")),
                       @Variant(id = "width",
                                source = "Width · right to left",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "宽度 · 从右向左")),
                       @Variant(id = "slice",
                                source = "First / last layer (from 1)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "起始层 / 结束层（从 1 开始）")),
                       @Variant(id = "counts",
                                source = "Min / max repetitions",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最少 / 最多重复次数")),
                       @Variant(id = "slice_bounds",
                                source = "Choose layers 1 to %s in this section.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "请选择本区段第 1 至 %s 层。")),
                       @Variant(id = "repeat_origin",
                                source = "Choose layers that exclude the controller.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "重复段不能包含主机，请调整层范围。")),
                       @Variant(id = "cells_limit",
                                source = "The largest layout exceeds %s cells.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "最大布局超过 %s 格，请缩小范围。")),
                       @Variant(id = "depth_limit",
                                source = "Too many nested rules.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "规则嵌套过深。")),
                       @Variant(id = "count_source",
                                source = "Repeat count",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "次数来源")),
                       @Variant(id = "auto",
                                source = "Automatic",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动匹配")),
                       @Variant(id = "adjust",
                                source = "Offset / divisor",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "偏移量 / 除数")),
                       @Variant(id = "formula",
                                source = "Round (measurement + offset) / divisor down.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "次数为（测量值 + 偏移量）÷ 除数，向下取整。")),
                       @Variant(id = "in_use",
                                source = "%s is still used by %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "%s 仍被 %s 引用，先解除关联。")),
                       @Variant(id = "count_bounds",
                                source = "Counts for %s must stay between %s and %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "%s 的计算次数应始终在 %s 到 %s 之间。")),
               })
final class RepeatForm {

    private RepeatForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition draft, int index) {
        var nodes = DraftGeometry.nodes(draft);
        var repeats = new ObjectArrayList<Repeat>();
        var sections = new ObjectArrayList<Fixed>();
        var names = new ObjectArrayList<String>();
        for (var node : nodes) {
            if (node instanceof Repeat repeat) {
                repeats.add(repeat);
                names.add(repeat.getId());
            } else if (node instanceof Fixed fixed) sections.add(fixed);
        }
        int selected = index < repeats.size() ? index : -1;
        form.target(names, selected);
        if (selected >= 0) {
            var repeat = repeats.get(selected);
            var min = (Constant<Integer>) repeat.getMinimum();
            var max = (Constant<Integer>) repeat.getMaximum();
            var range = form.bounds(tr("counts"), min.getValue(), max.getValue());
            var count = count(form, draft, repeat.getCount());
            form.removeRule(() -> DraftGeometry.replace(draft, repeat, repeat.getBody()));
            return () -> {
                var times = range.read(0, 128);
                return DraftGeometry.replace(draft, repeat, repeat.copy(repeat.getId(), repeat.getAxis(),
                        repeat.getDirection(), new Constant<>(times[0]), new Constant<>(times[1]), repeat.getBody(),
                        count.get()));
            };
        }
        var id = form.field(tr("name"), "repeat_" + (repeats.size() + 1));
        var indices = new ObjectArrayList<Integer>(sections.size());
        for (int i = 0; i < sections.size(); i++) indices.add(i);
        var part = form.choice(tr("section"), indices, 0, i -> {
            var block = sections.get(i);
            return Component
                    .literal((i + 1) + "  ·  " + block.width() + " × " + block.height() + " × " + block.depth());
        });
        var axis = form.choice(tr("axis"), ObjectList.of(PatternDirection.UP, PatternDirection.FRONT,
                PatternDirection.LEFT), PatternDirection.UP,
                value -> tr(value.isHeight() ? "height" :
                        value.isDepth() ? "depth" : "width"));
        int layer = Math.min(2, sections.getFirst().height());
        var span = form.bounds(tr("slice"), layer, layer);
        var range = form.bounds(tr("counts"), 1, 4);
        var count = count(form, draft, Count.Auto.INSTANCE);
        return () -> {
            String name = identifier(id);
            if (names.contains(name)) throw new IllegalArgumentException(tr("duplicate", name).getString());
            int[] slices = span.read(1, 128);
            int[] times = range.read(0, 128);
            return DraftGeometry.repeat(draft, sections.get(part.getValue().intValue()), axis.getValue(),
                    slices[0], slices[1], name, times[0], times[1], count.get());
        };
    }

    private static Supplier<Count> count(RuleForm form, PatternDefinition draft, Count current) {
        if (draft.getMeasurements().isEmpty()) return () -> Count.Auto.INSTANCE;
        var parameters = new ObjectArrayList<String>();
        parameters.add("");
        for (var measurement : draft.getMeasurements()) parameters.add(measurement.getParameter());
        var binding = current instanceof Dimension dimension ? dimension : null;
        var parameter = form.choice(tr("count_source"), parameters, binding == null ? "" : binding.getParameter(),
                name -> name.isEmpty() ? tr("auto") : Component.literal(name));
        var fields = form.bounds(tr("adjust"), binding == null ? 0 : binding.getOffset(),
                binding == null ? 1 : binding.getDivisor());
        fields.lower().getStyle().tooltips(tr("formula"));
        fields.upper().getStyle().tooltips(tr("formula"));
        fields.lower().setActive(binding != null);
        fields.upper().setActive(binding != null);
        parameter.setOnValueChanged(value -> {
            fields.lower().setActive(!value.isEmpty());
            fields.upper().setActive(!value.isEmpty());
        });
        return () -> parameter.getValue().isEmpty() ? Count.Auto.INSTANCE :
                new Dimension(parameter.getValue(), integer(fields.lower(), -128, 128),
                        integer(fields.upper(), 1, 128));
    }
}
