package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.lowdragmc.lowdraglib2.LDLib2;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.VanillaSpriteTexture;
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

    public GTTextFieldElement() {}

    public GTTextFieldElement(int x, int y, int width, int height) {
        UITemplate.setBounds(this, x, y, width, height);
    }

    /** The bordered number field between the two step buttons uses the vanilla edit box sprites. */
    public static GTTextFieldElement numeric(int x, int width, int height) {
        var field = new GTTextFieldElement(x, 0, width, height);
        field.getLayout().paddingHorizontal(4).paddingTop(3);
        if (LDLib2.isRemote()) {
            var normal = VanillaSpriteTexture.of("minecraft:widget/text_field");
            var focused = VanillaSpriteTexture.of("minecraft:widget/text_field_highlighted");
            field.getStyle().backgroundTexture(IGuiTexture.dynamic(() -> field.isFocused() ? focused : normal));
            field.textFieldStyle(style -> style.fontSize(9).textColor(-1).textShadow(true)
                    .errorColor(0xFFDF0000).focusOverlay(IGuiTexture.EMPTY));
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
        if (LDLib2.isRemote()) {
            super.onMouseDown(event);
        }
    }
}
