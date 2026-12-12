package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin.Offset;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Vector2f;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.DANGER;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.styleInput;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "new",
                                source = "+ New rule",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "+ 新建规则")),
                       @Variant(id = "rule",
                                source = "Rule",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "规则")),
                       @Variant(id = "remove",
                                source = "Remove rule",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "移除规则")),
                       @Variant(id = "name",
                                source = "Rule ID",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "规则 ID")),
                       @Variant(id = "invalid_name",
                                source = "Use letters, numbers, dots, underscores or hyphens.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "请用字母、数字、点、下划线或短横线填写 ID。")),
                       @Variant(id = "duplicate",
                                source = "Duplicate rule ID %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "规则 ID 重复，%s")),
                       @Variant(id = "range",
                                source = "Enter two integers between %s and %s, in ascending order.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "请输入 %s 到 %s 之间的整数，左值不能大于右值。")),
                       @Variant(id = "min",
                                source = "Minimum",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最小值")),
                       @Variant(id = "max",
                                source = "Maximum",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最大值")),
                       @Variant(id = "dir",
                                source = "Direction",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方向")),
                       @Variant(id = "front",
                                source = "Front",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "前")),
                       @Variant(id = "back_dir",
                                source = "Back",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "后")),
                       @Variant(id = "up",
                                source = "Up",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "上")),
                       @Variant(id = "down",
                                source = "Down",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "下")),
                       @Variant(id = "left",
                                source = "Left",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左")),
                       @Variant(id = "right",
                                source = "Right",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右")),
                       @Variant(id = "integer",
                                source = "Enter an integer between %s and %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "请输入 %s 到 %s 之间的整数。")),
               })
record RuleForm(MultiblockOptions panel, Runnable changed, IntConsumer focus,
                Consumer<Supplier<PatternDefinition>> remove) {

    private static final Pattern IDENTIFIER = Pattern.compile("[\\p{L}\\p{N}_.-]{1,64}");

    Supplier<Fixed> section(ObjectList<Fixed> sections) {
        var indices = new ObjectArrayList<Integer>(sections.size());
        for (int i = 0; i < sections.size(); i++) indices.add(i);
        var part = choice(tr("section"), indices, 0, i -> {
            var block = sections.get(i);
            return Component.literal((i + 1) + "  ·  " + block.width() + " × " + block.height() + " × " +
                    block.depth() + "  ·  " + block.getLayers().getFirst().getFirst());
        });
        return () -> sections.get(part.getValue().intValue());
    }

    void target(ObjectList<String> ids, int index) {
        if (ids.isEmpty()) return;
        var entries = new ObjectArrayList<Integer>(ids.size() + 1);
        for (int i = -1; i < ids.size(); i++) entries.add(i);
        var picker = select(tr("rule"), entries, index, i -> i < 0 ? tr("new") : Component.literal(ids.get(i)));
        picker.setOnValueChanged(value -> {
            picker.setValue(index, false);
            focus.accept(value);
        });
    }

    void removeRule(Supplier<PatternDefinition> action) {
        panel.row(tr("remove"), () -> remove.accept(action)).textStyle(style -> style.textColor(DANGER));
    }

    static String identifier(GTTextFieldElement input) {
        String id = input.getText().strip();
        if (!IDENTIFIER.matcher(id).matches()) throw new IllegalArgumentException(tr("invalid_name").getString());
        return id;
    }

    <T> Selector<T> choice(Component caption, ObjectList<T> values, T selected, Function<T, Component> label) {
        var picker = select(caption, values, selected, label);
        picker.setOnValueChanged(value -> changed.run());
        return picker;
    }

    static int integer(GTTextFieldElement input, int min, int max) {
        try {
            int value = Integer.parseInt(input.getText().strip());
            if (value >= min && value <= max) return value;
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(tr("integer", min, max).getString(), failure);
        }
        throw new IllegalArgumentException(tr("integer", min, max).getString());
    }

    Selector<PatternDirection> direction(Component label, PatternDirection value) {
        return choice(label, ObjectList.of(PatternDirection.values()), value,
                direction -> tr(direction == PatternDirection.BACK ? "back_dir" :
                        direction.name().toLowerCase(Locale.ROOT)));
    }

    Supplier<Offset> offset(Component label, Offset value) {
        panel.caption(label);
        int y = panel.nextRow(ROW);
        int step = (panel.rowWidth() + GAP) / 3;
        var width = input(0, y, step - GAP, tr("width"), Integer.toString(value.getWidth()));
        var height = input(step, y, step - GAP, tr("height"), Integer.toString(value.getHeight()));
        var depth = input(2 * step, y, panel.rowWidth() - 2 * step, tr("depth"), Integer.toString(value.getDepth()));
        return () -> new Offset(integer(depth, -128, 128), integer(height, -128, 128), integer(width, -128, 128));
    }

    record Bounds(GTTextFieldElement lower, GTTextFieldElement upper) {

        int[] read(int min, int max) {
            int first = integer(lower, min, max);
            int last = integer(upper, min, max);
            if (last < first) throw new IllegalArgumentException(tr("range", min, max).getString());
            return new int[] { first, last };
        }
    }

    Bounds bounds(Component caption, int first, int last) {
        panel.caption(caption);
        int y = panel.nextRow(ROW);
        int half = (panel.rowWidth() - GAP) / 2;
        return new Bounds(input(0, y, half, tr("min"), Integer.toString(first)),
                input(half + GAP, y, panel.rowWidth() - GAP - half, tr("max"), Integer.toString(last)));
    }

    GTTextFieldElement field(Component caption, String value) {
        panel.caption(caption);
        return input(0, panel.nextRow(ROW), panel.rowWidth(), caption, value);
    }

    GTTextFieldElement input(int x, int y, int width, Component caption, String value) {
        var input = new GTTextFieldElement(x, y, width, ROW);
        input.setAnyString().setText(value, false).setTextResponder(raw -> changed.run());
        input.getStyle().tooltips(caption);
        styleInput(input);
        panel.addScrollViewChild(input);
        return input;
    }

    <T> Selector<T> select(Component caption, ObjectList<T> values, T selected, Function<T, Component> label) {
        panel.caption(caption);
        var picker = new Selector<T>() {

            @Override
            protected void updateDialogPosition() {
                super.updateDialogPosition();
                var ui = getModularUI();
                if (ui == null) return;
                var anchor = localToWorld(new Vector2f(getPositionX(), getPositionY()));
                int height = getCandidates().size() > 5 ? 80 : getCandidates().size() * (ROW - 2) + GAP;
                if (anchor.y + ROW + height > ui.getScreenHeight() - GAP) {
                    float y = ui.ui.rootElement.worldToLocalLayoutOffset(anchor).y;
                    dialog.getLayout().top(y - height);
                }
            }
        };
        picker.selectorStyle(style -> style.maxItemCount(5).scrollerViewHeight(80));
        picker.getStyle().backgroundTexture(GuiTextures.BACKGROUND_INVERSE);
        picker.setValue(selected, false);
        picker.setCandidateUIProvider(value -> {
            var text = label.apply(value);
            var row = new GTLabelElement(text);
            row.getLayout().widthPercent(100).height(ROW - 2);
            row.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8)
                    .textColor(0xffffffff).textShadow(true).textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
            row.getStyle().tooltips(text);
            return row;
        });
        picker.setCandidates(values);
        UITemplate.setBounds(picker, 0, panel.nextRow(ROW), panel.rowWidth(), ROW);
        panel.addScrollViewChild(picker);
        return picker;
    }

    static Component tr(String key, Object... args) {
        return Component.translatable("gtpm.multiblock.editor." + key, args);
    }
}
