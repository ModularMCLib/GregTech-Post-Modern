package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint;
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint.Comparison;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.ROW;
import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "size",
                                source = "Size",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "尺寸约束")),
                       @Variant(id = "lhs",
                                source = "Left side",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左侧表达式")),
                       @Variant(id = "rhs",
                                source = "Right side",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右侧表达式")),
                       @Variant(id = "comparison",
                                source = "Comparison",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "比较方式")),
                       @Variant(id = "expression",
                                source = "Custom expression",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自定义表达式")),
                       @Variant(id = "expression_tip",
                                source = "Use width, height, depth, [parameter], integers and + - * / ( ). Division rounds down.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "可用 width、height、depth、[参数名]、整数和 + - * / ( )，除法向下取整。")),
                       @Variant(id = "expression_error",
                                source = "Invalid expression at character %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "表达式第 %s 个字符有误。")),
                       @Variant(id = "parameter_missing",
                                source = "Unknown measurement [%s]. Check the size constraint.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "找不到测量参数 [%s]，请检查尺寸约束。")),
               })
final class SizeForm {

    private SizeForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition draft, int index) {
        var labels = new ObjectArrayList<String>();
        for (var rule : draft.getSizeConstraints())
            labels.add(SizeExpression.render(rule.getLeft()) + " " + rule.getComparison().getSymbol() + " " +
                    SizeExpression.render(rule.getRight()));
        int selected = index < labels.size() ? index : -1;
        form.target(labels, selected);
        var current = selected < 0 ? null : draft.getSizeConstraints().get(selected);
        var values = ObjectArrayList.of("", "width", "height", "depth");
        for (var measure : draft.getMeasurements()) values.add("[" + measure.getParameter() + "]");
        var left = expression(form, tr("lhs"), values,
                current == null ? "height" : SizeExpression.render(current.getLeft()));
        var comparison = form.choice(tr("comparison"), ObjectList.of(Comparison.values()),
                current == null ? Comparison.GREATER_OR_EQUAL : current.getComparison(),
                op -> Component.literal(op.getSymbol()));
        var right = expression(form, tr("rhs"), values,
                current == null ? "1" : SizeExpression.render(current.getRight()));
        var message = form.field(tr("message"), current == null ? "" : current.getMessage());
        if (current != null) form.removeRule(() -> change(draft, selected, null));
        return () -> change(draft, selected, new PatternSizeConstraint(SizeExpression.parse(left.getText()),
                comparison.getValue(), SizeExpression.parse(right.getText()), message.getText().strip()));
    }

    private static GTTextFieldElement expression(RuleForm form, Component label, ObjectList<String> values,
                                                 String text) {
        var picker = form.select(label, values, values.contains(text) ? text : "",
                name -> name.isEmpty() ? tr("expression") : name.startsWith("[") ? Component.literal(name) : tr(name));
        var panel = form.panel();
        var input = form.input(0, panel.nextRow(ROW), panel.rowWidth(), tr("expression_tip"), text);
        input.setTextResponder(value -> {
            picker.setValue(values.contains(value) ? value : "", false);
            form.changed().run();
        });
        picker.setOnValueChanged(value -> {
            if (!value.isEmpty()) input.setText(value, true);
            else input.focus();
        });
        return input;
    }

    static PatternDefinition change(PatternDefinition draft, int index, @Nullable PatternSizeConstraint value) {
        var rules = new ObjectArrayList<>(draft.getSizeConstraints());
        if (value == null) rules.remove(index);
        else if (index < 0) rules.add(value);
        else rules.set(index, value);
        return draft.copy(draft.getKey(), draft.getAxes(), draft.getOrientation(), draft.getOrigin(),
                draft.getParameters(), draft.getFragments(), draft.getPredicates(), draft.getBody(),
                draft.getConstraints(),
                draft.getMeasurements(), rules);
    }
}
