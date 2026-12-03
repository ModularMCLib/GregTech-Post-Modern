package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.lowdragmc.lowdraglib2.LDLib2;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;

import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 text field facade for GTM pixel-positioned input fields.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-text-field", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTTextFieldElement extends TextField {

    public GTTextFieldElement() {
        getLayout().paddingHorizontal(3).paddingVertical(2);
    }

    public GTTextFieldElement(int x, int y, int width, int height) {
        this();
        UITemplate.setBounds(this, x, y, width, height);
        // Compact controls still need room for the full Minecraft font line and caret.
        getLayout().paddingVertical(Math.clamp((height - 9) / 2, 0, 2));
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
        if (LDLib2.isRemote()) {
            super.onMouseDown(event);
        }
    }
}
