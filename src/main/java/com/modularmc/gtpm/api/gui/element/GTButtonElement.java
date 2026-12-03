package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement.TextStyle;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle;
import com.lowdragmc.lowdraglib2.gui.util.UISoundUtils;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 button facade for GTM pixel-positioned textured buttons.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-button", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTButtonElement extends Button {

    private static final IGuiTexture HOVER_HIGHLIGHT = new ColorRectTexture(0x24FFFFFF);
    private static final IGuiTexture PRESS_SHADE = new ColorRectTexture(0x30000000);

    @Nullable
    private UIEventListener clickHandler;

    public GTButtonElement() {}

    public GTButtonElement(int x, int y, int width, int height) {
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTButtonElement(int x, int y, int width, int height, IGuiTexture texture,
                           Consumer<UIEvent> clickHandler) {
        setButtonTexture(texture);
        setOnClick(clickHandler::accept);
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTButtonElement setButtonTexture(IGuiTexture texture) {
        return setButtonTextures(texture, GuiTextures.group(texture, HOVER_HIGHLIGHT),
                GuiTextures.group(texture, PRESS_SHADE));
    }

    public GTButtonElement setButtonTextures(IGuiTexture baseTexture, IGuiTexture hoverTexture,
                                             IGuiTexture pressedTexture) {
        buttonStyle(style -> style
                .baseTexture(baseTexture)
                .hoverTexture(hoverTexture)
                .pressedTexture(pressedTexture));
        return this;
    }

    @Override
    public GTButtonElement setOnClick(@Nullable UIEventListener clickHandler) {
        this.clickHandler = clickHandler;
        return this;
    }

    @Override
    protected void onMouseDown(UIEvent event) {
        if (event.button != 0 || !isActiveInHierarchy()) {
            return;
        }
        GTPM.runOnClient(
                () -> UISoundUtils::playButtonClickSound);
        setButtonState(State.PRESSED);
        if (clickHandler != null) {
            clickHandler.handleEvent(event);
        }
    }

    @Override
    protected void onMouseUp(UIEvent event) {
        if (event.button == 0) {
            setButtonState(isSelfOrChildHover() ? State.HOVERED : State.DEFAULT);
        }
    }

    @Override
    public GTButtonElement setText(Component text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTButtonElement setText(String text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTButtonElement setText(String text, boolean translate) {
        super.setText(text, translate);
        return this;
    }

    @Override
    public GTButtonElement textStyle(Consumer<TextStyle> style) {
        super.textStyle(style);
        return this;
    }

    @Override
    public GTButtonElement buttonStyle(Consumer<ButtonStyle> style) {
        super.buttonStyle(style);
        return this;
    }

    @Override
    public GTButtonElement noText() {
        super.noText();
        return this;
    }

    @Override
    public GTButtonElement enableText() {
        super.enableText();
        return this;
    }

    @Override
    public GTButtonElement layout(Consumer<LayoutStyle> layout) {
        super.layout(layout);
        return this;
    }
}
