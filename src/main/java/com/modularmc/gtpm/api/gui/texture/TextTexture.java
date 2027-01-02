package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelperClient;
import com.lowdragmc.lowdraglib2.utils.LocalizationUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Text texture facade preserving GTM's legacy text layout modes.
 */
public class TextTexture extends TransformTexture {

    public String text = "";
    public int color = -1;
    public int backgroundColor;
    public int width;
    public float rollSpeed = 1;
    public boolean dropShadow;
    public TextType type = TextType.NORMAL;
    public Supplier<String> supplier;

    private List<String> texts = Collections.singletonList("");
    private boolean linesDirty = true;
    private long lastTick;

    public TextTexture() {
        this("A", -1);
        setWidth(50);
    }

    public TextTexture(String text) {
        this(text, -1);
        setDropShadow(true);
    }

    public TextTexture(String text, int color) {
        this.color = color;
        updateText(text);
    }

    public TextTexture(Supplier<String> text) {
        this("", -1);
        setSupplier(text);
        setDropShadow(true);
    }

    public TextTexture setSupplier(Supplier<String> supplier) {
        this.supplier = supplier;
        return this;
    }

    @Override
    public TextTexture copy() {
        var copy = new TextTexture(text, color);
        copy.type = type;
        copy.dropShadow = dropShadow;
        copy.rollSpeed = rollSpeed;
        copy.width = width;
        copy.backgroundColor = backgroundColor;
        copy.supplier = supplier;
        copy.copyTransform(this);
        return copy;
    }

    public TextTexture updateText(String text) {
        this.text = LocalizationUtils.format(text);
        linesDirty = true;
        return this;
    }

    public TextTexture setBackgroundColor(int color) {
        this.backgroundColor = color;
        return this;
    }

    @Override
    public TextTexture setColor(int color) {
        this.color = color;
        return this;
    }

    public TextTexture setDropShadow(boolean dropShadow) {
        this.dropShadow = dropShadow;
        return this;
    }

    public TextTexture setRollSpeed(float rollSpeed) {
        this.rollSpeed = rollSpeed;
        return this;
    }

    public TextTexture setWidth(int width) {
        this.width = width;
        linesDirty = true;
        return this;
    }

    public TextTexture setType(TextType type) {
        this.type = type;
        return this;
    }

    @Override
    public void updateTick() {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        long tick = Minecraft.getInstance().level.getGameTime();
        if (tick == lastTick) {
            return;
        }
        lastTick = tick;
        if (supplier != null) {
            updateText(supplier.get());
        }
    }

    private void rebuildLines() {
        if (!linesDirty) {
            return;
        }
        linesDirty = false;
        if (width > 0) {
            texts = Minecraft.getInstance().font.getSplitter().splitLines(text, width, Style.EMPTY).stream()
                    .map(FormattedText::getString)
                    .collect(Collectors.toList());
            if (texts.isEmpty()) {
                texts = Collections.singletonList(text);
            }
        } else {
            texts = Collections.singletonList(text);
        }
    }

    @Override
    protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
        updateTick();
        rebuildLines();
        if (backgroundColor != 0) {
            DrawerHelperClient.drawSolidRect(context, x, y, width, height, backgroundColor);
        }
        Font font = Minecraft.getInstance().font;
        int textHeight = font.lineHeight;
        if (type == TextType.NORMAL || type == TextType.LEFT || type == TextType.RIGHT) {
            drawStaticLines(context, x, y, width, height, font, textHeight);
        } else if (type == TextType.HIDE || type == TextType.LEFT_HIDE) {
            drawHideText(context, x, y, width, height, font, textHeight, type == TextType.LEFT_HIDE);
        } else if (type == TextType.ROLL || type == TextType.ROLL_ALWAYS ||
                type == TextType.LEFT_ROLL || type == TextType.LEFT_ROLL_ALWAYS) {
                    boolean left = type == TextType.LEFT_ROLL || type == TextType.LEFT_ROLL_ALWAYS;
                    boolean always = type == TextType.ROLL_ALWAYS || type == TextType.LEFT_ROLL_ALWAYS;
                    drawRollingText(context, x, y, width, height, font, textHeight, left, always);
                }
    }

    private void drawStaticLines(GUIContext context, float x, float y, float width, float height, Font font,
                                 int textHeight) {
        int totalHeight = textHeight * texts.size();
        for (int i = 0; i < texts.size(); i++) {
            String line = texts.get(i);
            int lineWidth = font.width(line);
            float drawX = switch (type) {
                case LEFT -> x;
                case RIGHT -> x + width - lineWidth;
                default -> x + (width - lineWidth) / 2f;
            };
            float drawY = y + (height - totalHeight) / 2f + i * font.lineHeight;
            context.graphics.text(font, line, (int) drawX, (int) drawY, color, dropShadow);
        }
    }

    private void drawHideText(GUIContext context, float x, float y, float width,
                              float height, Font font, int textHeight, boolean left) {
        if (UIElement.isMouseOverRect((int) x, (int) y, (int) width, (int) height, context.localMouseX, context.localMouseY) &&
                texts.size() > 1) {
            drawRollTextLine(context, x, y, width, height, font, textHeight, text);
            return;
        }
        String line = texts.getFirst() + (texts.size() > 1 ? ".." : "");
        if (left) {
            float drawY = y + (height - textHeight) / 2f;
            context.graphics.text(font, line, (int) x, (int) drawY, color, dropShadow);
        } else {
            drawTextLine(context, x, y, width, height, font, textHeight, line);
        }
    }

    private void drawRollingText(GUIContext context, float x, float y, float width,
                                 float height, Font font, int textHeight, boolean left, boolean always) {
        boolean hovered = UIElement.isMouseOverRect((int) x, (int) y, (int) width, (int) height, context.localMouseX, context.localMouseY);
        if (texts.size() > 1 && (always || hovered)) {
            drawRollTextLine(context, x, y, width, height, font, textHeight, text);
            return;
        }
        if (left) {
            float drawY = y + (height - textHeight) / 2f;
            context.graphics.text(font, texts.getFirst(), (int) x, (int) drawY, color, dropShadow);
        } else {
            drawTextLine(context, x, y, width, height, font, textHeight, texts.getFirst());
        }
    }

    private void drawRollTextLine(GUIContext context, float x, float y, float width, float height, Font font,
                                  int textHeight, String line) {
        float drawY = y + (height - textHeight) / 2f;
        float textWidth = font.width(line);
        float totalWidth = width + textWidth + 10;
        float from = x + width;
        context.enableScissor(x, y, width, height);
        var time = Math.abs((int) (System.currentTimeMillis() % 1000000));
        var progress = rollSpeed > 0 ? rollSpeed * time / 10 % totalWidth / totalWidth : 0.5f;
        context.graphics.text(font, line, (int) (from - progress * totalWidth), (int) drawY, color, dropShadow);
        context.disableScissor();
    }

    private void drawTextLine(GUIContext context, float x, float y, float width, float height, Font font,
                              int textHeight, String line) {
        int textWidth = font.width(line);
        float drawX = x + (width - textWidth) / 2f;
        float drawY = y + (height - textHeight) / 2f;
        context.graphics.text(font, line, (int) drawX, (int) drawY, color, dropShadow);
    }

    public int getLines() {
        rebuildLines();
        return texts.size();
    }

    public enum TextType {
        NORMAL,
        HIDE,
        ROLL,
        ROLL_ALWAYS,
        LEFT,
        RIGHT,
        LEFT_HIDE,
        LEFT_ROLL,
        LEFT_ROLL_ALWAYS
    }
}
