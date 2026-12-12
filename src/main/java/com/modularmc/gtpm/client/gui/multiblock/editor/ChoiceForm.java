package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Choice;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Choice.Alternative;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed;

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
                       @Variant(id = "branch",
                                source = "Branch",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "分支")),
                       @Variant(id = "variant",
                                source = "Variant ID",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "变体 ID")),
                       @Variant(id = "from",
                                source = "Replace symbol",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "将此符号")),
                       @Variant(id = "to",
                                source = "With",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "替换为")),
                       @Variant(id = "order",
                                source = "Matching order",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "匹配顺序")),
                       @Variant(id = "auto_order",
                                source = "Try all variants",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "尝试所有变体")),
                       @Variant(id = "original_first",
                                source = "Original first",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "原始变体优先")),
                       @Variant(id = "new_first",
                                source = "New variant first",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "新增变体优先")),
                       @Variant(id = "op",
                                source = "Action",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "操作")),
                       @Variant(id = "append",
                                source = "Add variant",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "新增变体")),
                       @Variant(id = "modify",
                                source = "Replace symbols",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "修改符号")),
                       @Variant(id = "prefer",
                                source = "Match this first",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "优先匹配此变体")),
                       @Variant(id = "drop",
                                source = "Delete variant",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "删除此变体")),
                       @Variant(id = "branch_source",
                                source = "Source variant",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "源变体")),
                       @Variant(id = "unchanged",
                                source = "No symbols changed. Check the section and both symbols.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "符号没有变化，请检查区段和替换目标。")),
                       @Variant(id = "nested",
                                source = "This variant has nested rules. Edit its sections directly.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "此变体含嵌套规则，请直接编辑对应区段。")),
                       @Variant(id = "duplicate_variant",
                                source = "This variant already exists.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "该变体已存在。")),
                       @Variant(id = "keep_variant",
                                source = "Keep this variant only",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "只保留选中变体")),
               })
final class ChoiceForm {

    private ChoiceForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition draft, int index) {
        var choices = new ObjectArrayList<Choice>();
        var sections = new ObjectArrayList<Fixed>();
        var ids = new ObjectArrayList<String>();
        for (var node : DraftGeometry.nodes(draft)) {
            if (node instanceof Choice choice) {
                choices.add(choice);
                ids.add(choice.getId());
            } else if (node instanceof Fixed fixed) sections.add(fixed);
        }
        int selected = index < choices.size() ? index : -1;
        form.target(ids, selected);
        var current = selected < 0 ? null : choices.get(selected);
        var name = current == null ? form.field(tr("name"), "branch_" + (ids.size() + 1)) : null;
        var part = current == null ? form.section(sections) : null;
        var action = current == null ? null : form.choice(tr("op"),
                ObjectList.of("append", "modify", "prefer", "auto_order", "drop", "keep_variant"), "append",
                RuleForm::tr);
        var source = current == null ? null : form.choice(tr("branch_source"), current.getAlternatives(),
                current.getAlternatives().getFirst(), item -> Component.literal(item.getId()));
        var id = form.field(tr("variant"), "variant_" + (current == null ? 1 : current.getAlternatives().size()));
        form.visibleWhen(() -> action == null || action.getValue().equals("append"));
        var from = PredicateForm.symbol(form, tr("from"), draft, 'A', true);
        form.visibleWhen(
                () -> action == null || action.getValue().equals("append") || action.getValue().equals("modify"));
        var to = PredicateForm.symbol(form, tr("to"), draft, '#', true);
        form.visibleWhen(
                () -> action == null || action.getValue().equals("append") || action.getValue().equals("modify"));
        var order = current ==
                null ? form.choice(tr("order"), ObjectList.of("auto_order", "original_first", "new_first"),
                        "auto_order", RuleForm::tr) : null;
        return () -> {
            if (current != null) {
                String op = action.getValue();
                return edit(draft, current, source.getValue(), op, op.equals("append") ? identifier(id) : "",
                        from.get(), to.get());
            }
            String key = identifier(name);
            if (ids.contains(key)) throw new IllegalArgumentException(tr("duplicate", key).getString());
            return create(draft, key, part.get(), identifier(id), from.get(), to.get(), order.getValue());
        };
    }

    static PatternDefinition create(PatternDefinition draft, String id, Fixed section, String variant,
                                    char from, char to, String order) {
        if ("base".equals(variant)) throw new IllegalArgumentException(tr("duplicate", variant).getString());
        var alternatives = ObjectArrayList.of(new Alternative("base", section),
                new Alternative(variant, substitute(section, from, to)));
        if ("new_first".equals(order)) alternatives.addFirst(alternatives.removeLast());
        return DraftGeometry.replace(draft, section, choice(id, alternatives, !"auto_order".equals(order)));
    }

    static PatternDefinition edit(PatternDefinition draft, Choice current, Alternative source, String operation,
                                  String name, char from, char to) {
        var alternatives = new ObjectArrayList<>(current.getAlternatives());
        boolean ordered = !current.getPriority().isEmpty();
        switch (operation) {
            case "prefer" -> {
                alternatives.remove(source);
                alternatives.addFirst(source);
                ordered = true;
            }
            case "drop" -> alternatives.remove(source);
            case "auto_order" -> ordered = false;
            case "keep_variant" -> {
                return DraftGeometry.replace(draft, current, source.getNode());
            }
            case "append", "modify" -> {
                var replacement = substitute(source.getNode(), from, to);
                boolean add = operation.equals("append");
                for (var alt : alternatives)
                    if ((add && alt.getId().equals(name)) || alt.getNode().equals(replacement))
                        throw new IllegalArgumentException(tr("duplicate_variant").getString());
                if (add) alternatives.add(new Alternative(name, replacement));
                else alternatives.set(alternatives.indexOf(source), new Alternative(source.getId(), replacement));
            }
            default -> throw new IllegalArgumentException(operation);
        }
        return DraftGeometry.replace(draft, current, alternatives.size() == 1 ? alternatives.getFirst().getNode() :
                choice(current.getId(), alternatives, ordered));
    }

    private static Choice choice(String id, ObjectList<Alternative> alternatives, boolean ordered) {
        var priority = ordered ? alternatives.stream().map(Alternative::getId).collect(ObjectArrayList.toList()) :
                ObjectList.<String>of();
        return new Choice(id, alternatives, priority);
    }

    private static Fixed substitute(PatternNode node, char from, char to) {
        if (!(node instanceof Fixed fixed)) throw new IllegalArgumentException(tr("nested").getString());
        var layers = new ObjectArrayList<ObjectList<String>>(fixed.depth());
        for (var layer : fixed.getLayers()) {
            var rows = new ObjectArrayList<String>(fixed.height());
            for (var row : layer) rows.add(row.replace(from, to));
            layers.add(rows);
        }
        if (fixed.getLayers().equals(layers)) throw new IllegalArgumentException(tr("unchanged").getString());
        return new Fixed(layers);
    }
}
