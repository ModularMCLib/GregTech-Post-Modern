package com.modularmc.gtpm.client.gui.multiblock;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;

import com.lowdragmc.lowdraglib2.gui.ui.Style;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.gui.ui.styletemplate.OreSprites;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.ROW;

/** Shared typography and hit targets for multiblock screens. */
@NullMarked
public final class MultiblockWidgets {

    private MultiblockWidgets() {}

    public static int ink() {
        return MachineUIStyles.palette().textColor();
    }

    public static int success() {
        return MachineUIStyles.palette().dark() ? 0xff93eb85 : 0xff245d15;
    }

    public static int danger() {
        return MachineUIStyles.palette().dark() ? 0xffff9388 : 0xff982520;
    }

    public static GTButtonElement button(int x, int y, int width, Component text) {
        var button = new GTButtonElement(x, y, width, ROW) {

            @Override
            protected void drawChildren(GUIContext context) {
                // Move the label and any item icon with the bevel. Keep the hit target fixed.
                context.pose.pushPose();
                context.pose.translate(0, faceOffset(), 0);
                super.drawChildren(context);
                context.pose.popPose();
            }
        };
        button.setText(text);
        button.getLayout().paddingAll(0);
        button.text.getLayout().widthPercent(100).heightPercent(100).marginAll(0).minWidth(0);
        button.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8)
                .textAlignHorizontal(Horizontal.CENTER).textAlignVertical(Vertical.CENTER)
                .textColor(ink()).textShadow(false).textWrap(TextWrap.HIDE));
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
        button.setButtonIcon(IGuiTexture.EMPTY, selected);
    }

    public static void parameterButton(GTButtonElement button, boolean open) {
        var caption = text(open ? "collapse" : "parameters");
        button.setText(caption);
        button.getStyle().tooltips(caption, Component.translatable("gtpm.multiblock.menu.help"));
        selected(button, open);
    }

    public static void primary(GTButtonElement button, boolean destructive) {
        var up = destructive ? OreSprites.BTN_DEFAULT_RED : OreSprites.BTN_DEFAULT_GREEN;
        var down = destructive ? OreSprites.BTN_PRESSED_RED : OreSprites.BTN_PRESSED_GREEN;
        Style.pipeline(StyleOrigin.USER, button.getButtonStyle(), style -> style
                .baseTexture(up).hoverTexture(up).pressedTexture(down));
        button.textStyle(style -> style.textColor(-1).textShadow(true));
    }

    public static GTButtonElement icon(GTButtonElement button, IGuiTexture icon) {
        return button.noText().setButtonIcon(icon, false);
    }

    public static GTButtonElement lever(int x, int y, int width, Component name, boolean enabled, Runnable click) {
        var control = action(x, y, width, name, click);
        control.setButtonTexture(IGuiTexture.EMPTY);
        control.textStyle(style -> style.textAlignHorizontal(Horizontal.LEFT));
        control.getLayout().paddingRight(26);
        control.getStyle().tooltips(text("toggle", name, text(enabled ? "on" : "off")));
        var handle = new UIElement();
        UITemplate.setBounds(handle, width - 24, 1, 24, 14);
        handle.getStyle().backgroundTexture(enabled ? OreSprites.SWITCH_ON : OreSprites.SWITCH_OFF);
        handle.setAllowHitTest(false);
        control.addChild(handle);
        return control;
    }

    public static GTLabelElement label(int x, int y, int width, Component text) {
        var label = new GTLabelElement(x, y, width, 10, text);
        label.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(9)
                .textAlignHorizontal(Horizontal.LEFT).textAlignVertical(Vertical.CENTER)
                .textColor(ink()).textShadow(false).textWrap(TextWrap.HIDE));
        label.getStyle().tooltips(text);
        return label;
    }

    public static void styleInput(GTTextFieldElement input) {
        input.getLayout().paddingHorizontal(5).paddingVertical(2);
        MachineUIStyles.withStyle((style, palette) -> {
            input.textFieldStyle(field -> field.fontSize(8).textColor(-1).cursorColor(-1).textShadow(true)
                    .focusOverlay(style.fieldFocus(palette)));
            input.getStyle().backgroundTexture(style.fieldBackground(palette));
        });
    }

    public static Component text(String key, Object... arguments) {
        return Component.translatable("gtpm.multiblock.configuration." + key, arguments);
    }

    public static Component displayName(String name) {
        return name.equals(MultiblockControllerMachine.DEFAULT_STRUCTURE) ? text("main") : Component.translatable(name);
    }
}
