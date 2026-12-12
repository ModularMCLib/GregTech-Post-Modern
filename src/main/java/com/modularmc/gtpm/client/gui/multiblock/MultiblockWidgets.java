package com.modularmc.gtpm.client.gui.multiblock;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.ResourceBorderTexture;
import com.modularmc.gtpm.api.gui.texture.ResourceTexture;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;

import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.ROW;

/** Shared typography and hit targets for multiblock screens. */
@NullMarked
public final class MultiblockWidgets {

    public static final int INK = 0xff181d23;
    public static final int ACCENT = 0xff075c72;
    public static final int SUCCESS = 0xff14632b;
    public static final int DANGER = 0xff982520;

    private static final ResourceTexture TABS = GuiTextures.resource("gtpm:textures/gui/tab/tabs_top.png");
    private static final IGuiTexture TAB = frame(TABS.getSubTexture(1 / 3f, 0, 1 / 3f, 0.5f), 28, 32, 4);
    private static final IGuiTexture ACTIVE_TAB = frame(TABS.getSubTexture(1 / 3f, 0.5f, 1 / 3f, 0.5f), 28, 32, 4);
    private static final IGuiTexture RELEASED = frame(GuiTextures.TOGGLE_BUTTON_BACK.getSubTexture(0, 0, 1, 0.5), 18,
            18, 1);
    private static final IGuiTexture PRESSED = frame(GuiTextures.TOGGLE_BUTTON_BACK.getSubTexture(0, 0.5, 1, 0.5), 18,
            18, 1);

    private MultiblockWidgets() {}

    // Keep the native pixel bevel even on wide text controls. Only stretch the flat center of each sprite.
    private static IGuiTexture frame(ResourceTexture sprite, int width, int height, int border) {
        var texture = new ResourceBorderTexture(sprite.imageLocation.toString(), width, height, border, border);
        texture.offsetX = sprite.offsetX;
        texture.offsetY = sprite.offsetY;
        texture.imageWidth = sprite.imageWidth;
        texture.imageHeight = sprite.imageHeight;
        return texture;
    }

    public static GTButtonElement button(int x, int y, int width, Component text) {
        var button = new GTButtonElement(x, y, width, ROW);
        button.setButtonTexture(GuiTextures.VANILLA_BUTTON).setText(text);
        button.getLayout().paddingAll(0);
        button.text.getLayout().widthPercent(100).heightPercent(100).marginAll(0).minWidth(0);
        button.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8)
                .textAlignHorizontal(Horizontal.CENTER).textAlignVertical(Vertical.CENTER)
                .textColor(INK).textShadow(false).textWrap(TextWrap.HIDE));
        button.getStyle().tooltips(text);
        return button;
    }

    public static GTButtonElement action(int x, int y, int width, Component text, Runnable action) {
        return button(x, y, width, text).setOnClick(event -> {
            event.stopPropagation();
            action.run();
        });
    }

    public static void selected(GTButtonElement button, boolean selected) {
        button.setButtonTexture(selected ? PRESSED : RELEASED);
    }

    public static void parameterButton(GTButtonElement button, boolean open) {
        var caption = text(open ? "collapse" : "parameters");
        button.setText(caption);
        button.getStyle().tooltips(caption, Component.translatable("gtpm.multiblock.menu.help"));
        selected(button, open);
    }

    public static void tab(GTButtonElement button, boolean selected) {
        button.setButtonTexture(selected ? ACTIVE_TAB : TAB);
    }

    public static GTButtonElement icon(GTButtonElement button, IGuiTexture icon) {
        return button.noText().setButtonTexture(GuiTextures.group(GuiTextures.VANILLA_BUTTON, icon));
    }

    public static GTLabelElement label(int x, int y, int width, Component text) {
        var label = new GTLabelElement(x, y, width, 10, text);
        label.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(9)
                .textAlignHorizontal(Horizontal.LEFT).textAlignVertical(Vertical.CENTER)
                .textColor(INK).textShadow(false).textWrap(TextWrap.HIDE));
        label.getStyle().tooltips(text);
        return label;
    }

    public static void styleInput(GTTextFieldElement input) {
        input.getLayout().paddingHorizontal(5).paddingVertical(2);
        input.textFieldStyle(style -> style.fontSize(8).textColor(0xffffffff).textShadow(true)
                .focusOverlay(GuiTextures.colorRect(0x303ac8ed)));
        input.getStyle().backgroundTexture(GuiTextures.group(GuiTextures.BACKGROUND_INVERSE,
                GuiTextures.colorRect(0x50000000)));
    }

    public static Component text(String key, Object... arguments) {
        return Component.translatable("gtpm.multiblock.configuration." + key, arguments);
    }

    public static Component displayName(String name) {
        return name.equals(MultiblockControllerMachine.DEFAULT_STRUCTURE) ? text("main") : Component.translatable(name);
    }
}
