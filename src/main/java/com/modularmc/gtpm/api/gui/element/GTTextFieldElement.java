package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;

import com.lowdragmc.lowdraglib2.gui.ui.Style;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;

import java.util.function.Consumer;
import java.util.function.LongUnaryOperator;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 text field facade for GTM pixel-positioned input fields.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-text-field", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTTextFieldElement extends TextField {

    public GTTextFieldElement() {}

    public GTTextFieldElement(int x, int y, int width, int height) {
        UITemplate.setBounds(this, x, y, width, height);
    }

    /** Keep the editable area between the two numeric step buttons. */
    public static GTTextFieldElement numeric(int x, int width, int height, LongUnaryOperator clamp) {
        var field = new GTTextFieldElement(x, 0, width, height) {

            @Override
            protected void onRawTextUpdate() {
                super.onRawTextUpdate();
                if (!isError()) return;

                // LDLib keeps the last accepted prefix when the typed number exceeds the range.
                long value;
                try {
                    value = Long.parseLong(getRawText());
                } catch (NumberFormatException incomplete) {
                    return;
                }
                long bounded = clamp.applyAsLong(value);
                if (bounded != value) setRawText(Long.toString(bounded));
            }

            @Override
            protected void onBlur(UIEvent event) {
                super.onBlur(event);
                if (isError()) setRawText(getText());
            }
        };
        field.getLayout().paddingHorizontal(4).paddingTop(3);
        if (GTPM.isClientThread()) {
            MachineUIStyles.withStyle((artwork, palette) -> {
                field.getStyle().set(StyleOrigin.USER, PropertyRegistry.BACKGROUND, artwork.fieldBackground(palette));
                Style.pipeline(StyleOrigin.USER, field.getTextFieldStyle(),
                        style -> style.fontSize(9).textColor(-1).textShadow(true)
                                .errorColor(0xFFFF7777).focusOverlay(artwork.fieldFocus(palette)));
            });
        }
        return field;
    }

    @Override
    public GTTextFieldElement setAnyString() {
        super.setAnyString();
        return this;
    }

    @Override
    public GTTextFieldElement setText(String text, boolean notify) {
        super.setText(text, notify);
        return this;
    }

    @Override
    public GTTextFieldElement setTextResponder(Consumer<String> textResponder) {
        super.setTextResponder(textResponder);
        return this;
    }

    /**
     * Keeps LDLib2's font-dependent caret placement on the logical client while preserving common event propagation.
     */
    @Override
    protected void onMouseDown(UIEvent event) {
        if (GTPM.isClientThread()) {
            super.onMouseDown(event);
        }
    }
}
