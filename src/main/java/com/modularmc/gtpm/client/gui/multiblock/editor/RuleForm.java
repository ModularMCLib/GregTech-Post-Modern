package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;

import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.ROW;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.styleInput;

@NullMarked
record RuleForm(MultiblockOptions panel, Runnable changed) {

    GTTextFieldElement field(Component caption, String value) {
        panel.caption(caption);
        var input = new GTTextFieldElement(0, panel.nextRow(ROW), panel.rowWidth(), ROW);
        input.setAnyString().setText(value, false).setTextResponder(raw -> changed.run());
        input.getStyle().tooltips(caption);
        styleInput(input);
        panel.addScrollViewChild(input);
        return input;
    }

    <T> Selector<T> select(Component caption, ObjectList<T> values, T selected, Function<T, Component> label) {
        panel.caption(caption);
        var picker = new Selector<T>();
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
