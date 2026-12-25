package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 scroller view facade for GTM pixel-positioned scroll containers.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-scroller-view", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTScrollerViewElement extends ScrollerView {

    public GTScrollerViewElement() {}

    public GTScrollerViewElement(int x, int y, int width, int height) {
        UITemplate.setBounds(this, x, y, width, height);
    }

    /** Reuses the machine slider and button artwork for a compact vertical scrollbar. */
    public static void styleCompactVerticalScrollbar(ScrollerView view, Component tooltip) {
        view.verticalScroller(scroller -> {
            scroller.getLayout().width(6).marginLeft(1).flexShrink(0).gapRow(0);
            scroller.headButton(button -> button.setDisplay(false));
            scroller.tailButton(button -> button.setDisplay(false));
            scroller.scrollContainer(track -> {
                UITemplate.setBackgroundTexture(track, GuiTextures.SLIDER_BACKGROUND_VERTICAL);
                track.getStyle().tooltips(tooltip);
            });
            scroller.scrollBar(thumb -> {
                thumb.buttonStyle(style -> style.baseTexture(GuiTextures.BUTTON)
                        .hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON));
                thumb.getStyle().tooltips(tooltip);
            });
        });
    }
}
