package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;

import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 label facade for GTM pixel-positioned text elements.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-label", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTLabelElement extends Label {

    /** Both machine palettes use a dark display behind these labels. */
    public static final int DISPLAY_TEXT_COLOR = 0xFFE4EFF1;

    public GTLabelElement() {
        this(Component.empty());
    }

    public GTLabelElement(Component text) {
        setText(text);
    }

    public GTLabelElement(String text, boolean translate) {
        setText(text, translate);
    }

    public GTLabelElement(int x, int y, int width, int height) {
        this(x, y, width, height, Component.empty());
    }

    public GTLabelElement(int x, int y, int width, int height, Component text) {
        this(text);
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTLabelElement(int x, int y, int width, int height, String text, boolean translate) {
        this(text, translate);
        UITemplate.setBounds(this, x, y, width, height);
    }

    @Override
    public GTLabelElement setValue(@Nullable Component value) {
        super.setValue(value);
        return this;
    }

    @Override
    public GTLabelElement setText(Component text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTLabelElement setText(String text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTLabelElement setText(String text, boolean translate) {
        super.setText(text, translate);
        return this;
    }

    @Override
    public GTLabelElement textStyle(Consumer<TextStyle> style) {
        super.textStyle(textStyle -> {
            style.accept(textStyle);
            // Legacy machine and cover labels use vanilla inventory gray on the window surface.
            Integer color = textStyle.getInline(PropertyRegistry.TEXT_COLOR);
            if (color != null && (color == 0x404040 || color == 0xFF404040)) {
                textStyle.setInline(PropertyRegistry.TEXT_COLOR, null);
                usePaletteTextColor();
            }
        });
        return this;
    }

    @Override
    public GTLabelElement layout(Consumer<LayoutStyle> layout) {
        super.layout(layout);
        return this;
    }

    /** Apply the selected palette without overriding a label's explicit status color. */
    public GTLabelElement usePaletteTextColor() {
        getTextStyle().set(StyleOrigin.USER, PropertyRegistry.TEXT_COLOR, MachineUIStyles.palette().textColor());
        return this;
    }

    public GTLabelElement setTextColor(int color) {
        textStyle(style -> style.textColor(color));
        return this;
    }

    public GTLabelElement setTextShadow(boolean textShadow) {
        textStyle(style -> style.textShadow(textShadow));
        return this;
    }

    public GTLabelElement setTextWrap(TextWrap textWrap) {
        textStyle(style -> style.textWrap(textWrap));
        return this;
    }

    public GTLabelElement setTextAlignHorizontal(Horizontal horizontal) {
        textStyle(style -> style.textAlignHorizontal(horizontal));
        return this;
    }

    public GTLabelElement setTextAlignVertical(Vertical vertical) {
        textStyle(style -> style.textAlignVertical(vertical));
        return this;
    }

    public GTLabelElement setFontSize(float fontSize) {
        textStyle(style -> style.fontSize(fontSize));
        return this;
    }
}
