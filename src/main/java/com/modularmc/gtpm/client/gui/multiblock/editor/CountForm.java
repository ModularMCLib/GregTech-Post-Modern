package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternConstraint;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternConstraint.Count;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternConstraint.Scope;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "count",
                                source = "Count",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "数量约束")),
                       @Variant(id = "fact",
                                source = "Symbol or fact",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "符号或事实标签")),
                       @Variant(id = "scope",
                                source = "Count within",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "统计范围")),
                       @Variant(id = "scope_all",
                                source = "Entire structure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "整个结构")),
                       @Variant(id = "scope_repeat",
                                source = "Repeat group · %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "整组重复段 · %s")),
                       @Variant(id = "scope_node",
                                source = "Each instance · %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每个实例 · %s")),
                       @Variant(id = "scope_fragment",
                                source = "Fragment · %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "片段 · %s")),
                       @Variant(id = "amount",
                                source = "Min / max matches",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最少 / 最多匹配数")),
                       @Variant(id = "message",
                                source = "Failure message (optional)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "不满足时的提示（可选）")),
                       @Variant(id = "used_scope",
                                source = "Remove the constraint on %s first.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请先移除 %s 的数量约束。")),
               })
final class CountForm {

    private CountForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition draft, int index) {
        var labels = new ObjectArrayList<String>();
        for (var item : draft.getConstraints()) {
            var rule = (Count) item;
            labels.add(rule.getFact() + "  ·  " + rule.getMinimum() + " – " + rule.getMaximum());
        }
        int selected = index < labels.size() ? index : -1;
        form.target(labels, selected);
        var rule = selected < 0 ? null : (Count) draft.getConstraints().get(selected);
        var choices = facts(draft);
        var fact = form.choice(tr("fact"), choices, rule == null ? choices.getFirst() : rule.getFact(),
                key -> key.startsWith("token:") && key.length() == 7 &&
                        draft.getPredicates().containsKey(key.charAt(6)) ?
                                PredicateForm.label(draft, key.charAt(6)) : Component.literal(key));
        var scope = form.choice(tr("scope"), scopes(draft), rule == null ? Scope.All.INSTANCE : rule.getScope(),
                CountForm::label);
        var amount = form.bounds(tr("amount"), rule == null ? 1 : rule.getMinimum(),
                rule == null ? 65536 : rule.getMaximum());
        var message = form.field(tr("message"), rule == null ? "" : rule.getMessage());
        if (rule != null) form.removeRule(() -> change(draft, selected, null));
        return () -> {
            int[] bounds = amount.read(0, 65536);
            return change(draft, selected, new Count(fact.getValue(), scope.getValue(), bounds[0], bounds[1],
                    message.getText().strip()));
        };
    }

    private static ObjectList<String> facts(PatternDefinition draft) {
        var keys = new ObjectLinkedOpenHashSet<String>();
        for (var entry : draft.getPredicates().char2ObjectEntrySet()) {
            keys.add("token:" + entry.getCharKey());
            keys.addAll(entry.getValue().getFacts());
            var part = PartRule.read(entry.getValue());
            if (part != null) {
                keys.add("part");
                keys.add("part." + part.ability());
            }
        }
        keys.add("token:#");
        keys.add("token:~");
        return new ObjectArrayList<>(keys);
    }

    private static ObjectList<Scope> scopes(PatternDefinition draft) {
        var result = new ObjectArrayList<Scope>();
        result.add(Scope.All.INSTANCE);
        for (var node : DraftGeometry.nodes(draft)) {
            if (node instanceof PatternNode.Repeat repeat) {
                result.add(new Scope.Repeat(repeat.getId()));
                result.add(new Scope.Node(repeat.getId()));
            } else if (node instanceof PatternNode.Choice choice) result.add(new Scope.Node(choice.getId()));
            else if (node instanceof PatternNode.Assembly assembly)
                for (var slot : assembly.getSlots()) result.add(new Scope.Node(slot.getId()));
        }
        for (var name : draft.getFragments().keySet()) result.add(new Scope.Fragment(name));
        return result;
    }

    private static Component label(Scope scope) {
        return switch (scope) {
            case Scope.All all -> tr("scope_all");
            case Scope.Node node -> tr("scope_node", node.getId());
            case Scope.Repeat repeat -> tr("scope_repeat", repeat.getId());
            case Scope.Fragment fragment -> tr("scope_fragment", fragment.getId());
        };
    }

    static void validate(PatternDefinition draft) {
        if (draft.getConstraints().isEmpty()) return;
        var scopes = scopes(draft);
        var facts = facts(draft);
        for (var constraint : draft.getConstraints()) {
            var count = (Count) constraint;
            if (!scopes.contains(count.getScope()))
                throw new IllegalArgumentException(tr("used_scope", label(count.getScope())).getString());
            if (!facts.contains(count.getFact()))
                throw new IllegalArgumentException(tr("used_scope", count.getFact()).getString());
        }
    }

    static PatternDefinition change(PatternDefinition draft, int index, @Nullable Count value) {
        var constraints = new ObjectArrayList<PatternConstraint>(draft.getConstraints());
        if (value == null) constraints.remove(index);
        else if (index < 0) constraints.add(value);
        else constraints.set(index, value);
        return draft.copy(draft.getKey(), draft.getAxes(), draft.getOrientation(), draft.getOrigin(),
                draft.getParameters(), draft.getFragments(), draft.getPredicates(), draft.getBody(), constraints,
                draft.getMeasurements(), draft.getSizeConstraints());
    }
}
