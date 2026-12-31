package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.ResourceBorderTexture;

import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * LDLib2 scroller view facade for GTM pixel-positioned scroll containers.
 */
@NullMarked
@LDLRegister(name = GTPM.MOD_ID + "-scroller-view", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTScrollerViewElement extends ScrollerView {

    private static final ResourceBorderTexture THUMB_HOVER = new ResourceBorderTexture(Sprite.BUTTON_HOVER, 16, 5);
    private static final IGuiTexture UP_ARROW = GuiTextures.BUTTON_LEFT.copy().rotate(90);

    public GTScrollerViewElement() {
        viewPort.getStyleBag().removeCandidates(PropertyRegistry.BACKGROUND,
                slot -> slot.origin() == StyleOrigin.DEFAULT);
        styleScrollbar(verticalScroller);
        styleScrollbar(horizontalScroller);
        styleArrow(verticalScroller.headButton, UP_ARROW);
        styleArrow(verticalScroller.tailButton, GuiTextures.ICON_DOWN);
        styleArrow(horizontalScroller.headButton, GuiTextures.BUTTON_LEFT);
        styleArrow(horizontalScroller.tailButton, GuiTextures.BUTTON_RIGHT);
    }

    public GTScrollerViewElement(int x, int y, int width, int height) {
        this();
        UITemplate.setBounds(this, x, y, width, height);
    }

    private static void styleArrow(Button button, IGuiTexture icon) {
        button.getLayout().paddingAll(0);
        button.buttonStyle(style -> style.baseTexture(icon)
                .hoverTexture(GuiTextures.group(GuiTextures.HOVER_OVERLAY, icon))
                .pressedTexture(GuiTextures.group(GuiTextures.BACKGROUND_INVERSE, icon)));
    }

    private static void styleScrollbar(Scroller scroller) {
        UITemplate.setBackgroundTexture(scroller.scrollContainer, GuiTextures.BACKGROUND_INVERSE);
        // LDLib's default button padding can force a slim thumb past the end of the track.
        scroller.scrollBar.getLayout().paddingAll(0);
        scroller.scrollBar.buttonStyle(style -> style.baseTexture(GuiTextures.BUTTON)
                .hoverTexture(THUMB_HOVER).pressedTexture(THUMB_HOVER));
    }

    /** Configure a fixed-row list once during construction. The positive step includes the gap between rows. */
    public static void scrollByRow(ScrollerView view, int step) {
        scrollByStep(view, ScrollerMode.VERTICAL, step);
    }

    /** Configure a slot grid once at construction. Each wheel step moves one complete row or column. */
    public void scrollBySlot(ScrollerMode mode, int step) {
        scrollByStep(this, mode, step);
        // Moving the container changes screen coordinates without triggering the slots' own layout callbacks.
        UIEventListener refreshSlots = event -> viewContainer.selfAndAllChildren().filter(ItemSlot.class::isInstance)
                .map(ItemSlot.class::cast).forEach(ItemSlot::updateSlotPosition);
        viewContainer.addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots);
        viewPort.addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots);
        addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots);
    }

    private static void scrollByStep(ScrollerView view, ScrollerMode mode, int step) {
        view.scrollerStyle(style -> style.mode(mode)
                .verticalScrollDisplay(ScrollDisplay.NEVER).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0).minScrollPixel(step).maxScrollPixel(step));
        view.viewPort.getLayout().paddingAll(0).minWidth(0).minHeight(0);
        UITemplate.setBackgroundTexture(view.viewPort, IGuiTexture.EMPTY);
        view.viewPort.addEventListener(UIEvents.MOUSE_WHEEL, event -> event.hasHandler = true);
    }

    /** Applies a six-pixel track to plain and virtual lists, preserving existing tooltips if none is supplied. */
    public static void styleCompactVerticalScrollbar(ScrollerView view, @Nullable Component tooltip) {
        view.verticalScroller(scroller -> {
            if (!(view instanceof GTScrollerViewElement)) styleScrollbar(scroller);
            scroller.getLayout().width(6).marginLeft(1).flexShrink(0).gapRow(0);
            scroller.headButton(button -> button.setDisplay(false));
            scroller.tailButton(button -> button.setDisplay(false));
            if (tooltip != null) {
                scroller.scrollContainer.getStyle().tooltips(tooltip);
                scroller.scrollBar.getStyle().tooltips(tooltip);
            }
        });
    }
}
