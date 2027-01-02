package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.lowdragmc.lowdraglib2.client.font.LDFonts;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle;
import com.lowdragmc.lowdraglib2.gui.util.UISoundUtils;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import lombok.Getter;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * LDLib2 facade for styled component text rendering and local component click handling.
 */
@NullMarked
@LDLRegister(name = GTPM.MOD_ID + "-component-panel", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTComponentPanelElement extends UIElement {

    private static final Identifier BUTTON = GTPM.id("component_button");

    private int x;
    private int y;
    private int width;
    private int height;
    @Getter
    private int maxWidthLimit;
    @Nullable
    private Consumer<List<Component>> textSupplier;
    @Nullable
    private Supplier<List<Component>> textSnapshot;
    @Nullable
    private BiConsumer<String, UIEvent> clickHandler;
    @Getter
    private List<Component> lastText = new ArrayList<>();
    @Getter
    private List<FormattedCharSequence> cacheLines = Collections.emptyList();
    @Getter
    private boolean center;
    @Getter
    private int space = 2;

    public GTComponentPanelElement() {
        UITemplate.setBounds(this, 0, 0, 0, 0);
        addEventListener(UIEvents.MOUSE_DOWN, this::onMouseDown);
        addEventListener(UIEvents.HOVER_TOOLTIPS, this::onHoverTooltips);
    }

    public GTComponentPanelElement(int x, int y, Consumer<List<Component>> textSupplier) {
        this();
        moveTo(x, y);
        this.textSupplier = textSupplier;
        refreshTextFromSupplier();
    }

    public GTComponentPanelElement(int x, int y, List<Component> text) {
        this();
        moveTo(x, y);
        this.lastText = new ArrayList<>(text);
        refreshDisplayText();
    }

    /**
     * Reads an immutable text snapshot. The supplier publishes a new list when the text changes.
     */
    public GTComponentPanelElement(int x, int y, Supplier<List<Component>> textSnapshot) {
        this();
        moveTo(x, y);
        this.textSnapshot = textSnapshot;
        refreshTextFromSupplier();
    }

    public static Component withButton(Component textComponent, String componentData) {
        Style style = textComponent.getStyle()
                .withClickEvent(new ClickEvent.Custom(BUTTON, Optional.of(StringTag.valueOf(componentData))))
                .withColor(ChatFormatting.YELLOW);
        return textComponent.copy().withStyle(style);
    }

    public static Component withButton(Component textComponent, String componentData, int color) {
        Style style = textComponent.getStyle()
                .withClickEvent(new ClickEvent.Custom(BUTTON, Optional.of(StringTag.valueOf(componentData))))
                .withColor(color);
        return textComponent.copy().withStyle(style);
    }

    public static Component withHoverTextTranslate(Component textComponent, Component hover) {
        Style style = textComponent.getStyle()
                .withHoverEvent(new HoverEvent.ShowText(hover));
        return textComponent.copy().withStyle(style);
    }

    public GTComponentPanelElement setMaxWidthLimit(int maxWidthLimit) {
        this.maxWidthLimit = maxWidthLimit;
        refreshDisplayText();
        return this;
    }

    public GTComponentPanelElement setCenter(boolean center) {
        this.center = center;
        refreshDisplayText();
        return this;
    }

    public GTComponentPanelElement setSpace(int space) {
        this.space = space;
        refreshDisplayText();
        return this;
    }

    public GTComponentPanelElement textSupplier(@Nullable Consumer<List<Component>> textSupplier) {
        this.textSnapshot = null;
        this.textSupplier = textSupplier;
        refreshTextFromSupplier();
        return this;
    }

    public GTComponentPanelElement setTextSupplier(@Nullable Consumer<List<Component>> textSupplier) {
        return textSupplier(textSupplier);
    }

    public GTComponentPanelElement clickHandler(@Nullable BiConsumer<String, UIEvent> clickHandler) {
        this.clickHandler = clickHandler;
        return this;
    }

    public GTComponentPanelElement setClickHandler(@Nullable BiConsumer<String, UIEvent> clickHandler) {
        return clickHandler(clickHandler);
    }

    public GTComponentPanelElement setText(List<Component> text) {
        this.lastText = new ArrayList<>(text);
        refreshDisplayText();
        return this;
    }

    @Override
    public GTComponentPanelElement layout(Consumer<LayoutStyle> layout) {
        super.layout(layout);
        return this;
    }

    @Override
    public void screenTick() {
        refreshTextFromSupplier();
        super.screenTick();
    }

    @Override
    public boolean isIntersectWithPoint(double localX, double localY) {
        if (!GTPM.isClientSide() || !super.isIntersectWithPoint(localX, localY)) {
            return false;
        }
        Style style = getStyleUnderMouse(localX, localY);
        return style != null && (style.getClickEvent() != null || style.getHoverEvent() != null);
    }

    @Override
    public void drawBackgroundAdditional(IGUIContext context) {
        if (!(context instanceof GUIContext guiContext) || cacheLines.isEmpty()) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        for (int i = 0; i < cacheLines.size(); i++) {
            FormattedCharSequence cacheLine = cacheLines.get(i);
            float lineX = getLineX(font, cacheLine);
            float lineY = getPositionY() + i * (font.lineHeight + space);
            LDFonts.drawText(guiContext, font, cacheLine, lineX, lineY, -1, false);
        }
    }

    private void moveTo(int x, int y) {
        this.x = x;
        this.y = y;
        applyBounds();
    }

    private void refreshTextFromSupplier() {
        if (textSnapshot != null) {
            List<Component> text = textSnapshot.get();
            if (lastText != text) {
                lastText = text;
                refreshDisplayText();
            }
            return;
        }
        if (textSupplier == null) {
            return;
        }
        List<Component> textBuffer = new ArrayList<>();
        textSupplier.accept(textBuffer);
        if (!lastText.equals(textBuffer)) {
            lastText = textBuffer;
            refreshDisplayText();
        }
    }

    private void refreshDisplayText() {
        if (!GTPM.isClientSide()) {
            return;
        }
        formatDisplayText();
        updateComponentTextSize();
    }

    private void formatDisplayText() {
        Font font = Minecraft.getInstance().font;
        int maxTextWidth = maxWidthLimit == 0 ? Integer.MAX_VALUE : maxWidthLimit;
        List<FormattedCharSequence> wrappedLines = new ArrayList<>();
        for (Component textComponent : lastText) {
            wrappedLines.addAll(ComponentRenderUtils.wrapComponents(textComponent, maxTextWidth, font));
        }
        cacheLines = wrappedLines;
    }

    private void updateComponentTextSize() {
        Font font = Minecraft.getInstance().font;
        int totalHeight = cacheLines.size() * (font.lineHeight + space);
        if (totalHeight > 0) {
            totalHeight -= space;
        }

        int totalWidth;
        if (center) {
            totalWidth = maxWidthLimit;
        } else {
            int maxStringWidth = 0;
            for (FormattedCharSequence line : cacheLines) {
                maxStringWidth = Math.max(font.width(line), maxStringWidth);
            }
            totalWidth = maxWidthLimit == 0 ? maxStringWidth : Math.min(maxWidthLimit, maxStringWidth);
        }

        width = totalWidth;
        height = totalHeight;
        applyBounds();
    }

    private void applyBounds() {
        UITemplate.setBounds(this, x, y, width, height);
    }

    @Nullable
    protected Style getStyleUnderMouse(double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        int lineHeight = font.lineHeight + space;
        if (lineHeight <= 0) {
            return null;
        }

        double relativeY = mouseY - getPositionY();
        if (relativeY < 0) {
            return null;
        }

        int selectedLine = (int) (relativeY / lineHeight);
        if (selectedLine < 0 || selectedLine >= cacheLines.size()) {
            return null;
        }
        if (relativeY - selectedLine * lineHeight >= font.lineHeight) {
            return null;
        }

        FormattedCharSequence cacheLine = cacheLines.get(selectedLine);
        float lineX = getLineX(font, cacheLine);
        if (mouseX < lineX) {
            return null;
        }
        // ClickableStyleFinder excludes hover-only styles. Scan both using the same prepared glyph bounds.
        var line = new GuiTextRenderState(font, cacheLine, new Matrix3x2f(), 0, 0, -1, 0, false, true, null);
        var result = new Style[1];
        ActiveTextCollector.findElementUnderCursor(line, (float) (mouseX - lineX),
                (float) (relativeY - selectedLine * lineHeight), style -> result[0] = style);
        return result[0];
    }

    private float getLineX(Font font, FormattedCharSequence cacheLine) {
        if (center) {
            int lineWidth = font.width(cacheLine);
            return getPositionX() + (getSizeWidth() - lineWidth) / 2f;
        }
        return getPositionX();
    }

    private void onMouseDown(UIEvent event) {
        if (!GTPM.isClientSide()) {
            event.hasHandler = false;
            return;
        }
        ClientEventHandlers.onMouseDown(this, event);
    }

    private void onHoverTooltips(UIEvent event) {
        if (GTPM.isClientSide()) {
            ClientEventHandlers.onHoverTooltips(this, event);
        }
    }

    private static final class ClientEventHandlers {

        private static void onMouseDown(GTComponentPanelElement panel, UIEvent event) {
            Style style = panel.getStyleUnderMouse(event.x, event.y);
            if (style == null || !(style.getClickEvent() instanceof ClickEvent.Custom click) ||
                    !BUTTON.equals(click.id()) || !(click.payload().orElse(null) instanceof StringTag data)) {
                event.hasHandler = false;
                return;
            }

            if (panel.clickHandler != null) {
                panel.clickHandler.accept(data.value(), event);
            }
            UISoundUtils.playButtonClickSound();
            event.stopPropagation();
        }

        private static void onHoverTooltips(GTComponentPanelElement panel, UIEvent event) {
            ModularUI modularUI = panel.getModularUI();
            if (modularUI == null) {
                return;
            }

            Style style = panel.getStyleUnderMouse(modularUI.getLastMouseX(), modularUI.getLastMouseY());
            if (style != null && style.getHoverEvent() instanceof HoverEvent.ShowText hover) {
                event.hoverTooltips = HoverTooltips.create(hover.value());
            }
        }
    }
}
