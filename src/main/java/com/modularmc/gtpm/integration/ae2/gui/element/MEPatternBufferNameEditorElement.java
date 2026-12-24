package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;

import lombok.Getter;
import org.lwjgl.glfw.GLFW;

/** Inline name editor in the Pattern Buffer's network status row. */
@TransVariants(keyPrefix = "gui.gtpm.rename",
               value = {
                       @Variant(id = "desc", source = "Rename Pattern Buffer",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重命名样板总成")),
                       @Variant(id = "confirm", source = "Save name",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "保存名称")),
                       @Variant(id = "keys", source = "Enter to save, Esc to cancel",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "回车保存，Esc 取消"))
               })
public final class MEPatternBufferNameEditorElement extends UIElement {

    static final int WIDTH = 70;
    static final int BUTTON_SIZE = 10;
    private static final int BUTTON_X = WIDTH - BUTTON_SIZE;

    private final MEPatternBufferPartMachine machine;
    @Getter
    private final GTTextFieldElement textField;
    @Getter
    private final GTButtonElement toggleButton;
    @Getter
    private boolean editing;
    private boolean closeMenuOnEscape;

    public MEPatternBufferNameEditorElement(int x, int y, MEPatternBufferPartMachine machine) {
        this.machine = machine;
        UITemplate.setBounds(this, x, y, WIDTH, BUTTON_SIZE);
        setAllowHitTest(false);
        textField = new GTTextFieldElement(0, 0, BUTTON_X - 2, BUTTON_SIZE).setAnyString().useMachineInset();
        textField.getLayout().paddingHorizontal(2).paddingVertical(0);
        textField.textFieldStyle(style -> style.fontSize(9).placeholder(Component.empty()));
        textField.getStyle().tooltips(Component.translatable("gui.gtpm.rename.keys"));
        textField.setVisible(false);
        textField.setActive(false);
        textField.addEventListener(UIEvents.FOCUS, event -> {
            var ui = textField.getModularUI();
            closeMenuOnEscape = ui.shouldCloseOnEsc();
            ui.shouldCloseOnEsc(false);
        });
        textField.addEventListener(UIEvents.BLUR,
                event -> textField.getModularUI().shouldCloseOnEsc(closeMenuOnEscape));
        textField.addEventListener(UIEvents.KEY_DOWN, this::onEditorKey, true);
        toggleButton = new GTButtonElement(BUTTON_X, 0, BUTTON_SIZE, BUTTON_SIZE, GuiTextures.BUTTON, this::toggleEditing);
        refreshButton();
        addChildren(textField, toggleButton);
    }

    private void toggleEditing(UIEvent event) {
        if (editing) {
            finishEditing(true);
        } else {
            editing = true;
            textField.setText(machine.getCustomName(), false);
            textField.setVisible(true);
            textField.setActive(true);
            textField.focus();
            refreshButton();
        }
        event.hasHandler = true;
    }

    private void onEditorKey(UIEvent event) {
        if (event.keyCode == GLFW.GLFW_KEY_ESCAPE) {
            finishEditing(false);
        } else if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            finishEditing(true);
        } else {
            return;
        }
        event.stopImmediatePropagation();
        event.hasHandler = true;
    }

    private void finishEditing(boolean confirm) {
        if (confirm) machine.rpcToServer("setMEPatternBufferName", textField.getText());
        editing = false;
        textField.blur();
        textField.setVisible(false);
        textField.setActive(false);
        refreshButton();
    }

    private void refreshButton() {
        toggleButton.setText(Component.literal(editing ? "\u2714" : "\u270e"));
        toggleButton.getStyle().tooltips(Component.translatable(editing ? "gui.gtpm.rename.confirm" : "gui.gtpm.rename.desc"));
    }
}
