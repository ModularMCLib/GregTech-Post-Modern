package com.modularmc.gtpm.client.tooltip;

import com.modularmc.gtpm.api.tooltip.TipMeter;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.core.mixins.client.GuiGraphicsAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ClientTipLine implements ClientTooltipComponent {

    private static final int LINE_HEIGHT = 10;
    private static final int BAR_HEIGHT = 4;
    private static final int BAR_MAX_WIDTH = 114;
    private static final int LIGHT = 0xF000F0;
    private static final int INDENT = 11;
    private static final Style BODY = Style.EMPTY.withColor(0xAAAAAA);
    private static final Style HEADING = Style.EMPTY.withColor(0xFFAA00);
    private static final Style BONUS = Style.EMPTY.withColor(0x55FF55);
    private static final Style WARNING = Style.EMPTY.withColor(0xFF5555);
    private static final Style DETAIL = Style.EMPTY.withColor(0x8C8C8C);
    private static final Style LORE = Style.EMPTY.withColor(0x7E7E7E);

    private final TooltipLayout.Row row;
    private final ObjectArrayList<FormattedCharSequence> text;
    private final int indent;
    private final int width;
    private final int meterWidth;

    public ClientTipLine(TooltipLayout.Row row) {
        this.row = row;
        Font font = Minecraft.getInstance().font;
        TipRole role = row.line().role();
        indent = indent(role);
        int contentWidth = Math.max(1, row.maxWidth() - indent);
        meterWidth = Math.min(BAR_MAX_WIDTH, contentWidth);
        text = new ObjectArrayList<>(1);
        Language language = Language.getInstance();
        font.getSplitter().splitLines(row.line().text(), contentWidth, style(role),
                (line, wrapped) -> text.add(language.getVisualOrder(line)));
        int measured = row.line().meter() == null ? 0 : meterWidth + indent;
        for (FormattedCharSequence line : text) measured = Math.max(measured, font.width(line) + indent);
        width = measured;
    }

    static int indent(TipRole role) {
        return switch (role) {
            case FEATURE, REQUIREMENT, BONUS, PENALTY, WARNING, SUPPORTED, UNSUPPORTED, DETAIL, KEY, LEFT_CLICK, RIGHT_CLICK, MIDDLE_CLICK, EXPAND -> INDENT;
            default -> 0;
        };
    }

    /** Supply defaults at layout time so translated arguments keep their own colors, including after wrapping. */
    static Style style(TipRole role) {
        return switch (role) {
            case HEADING -> HEADING;
            case BONUS -> BONUS;
            case PENALTY, WARNING -> WARNING;
            case DETAIL -> DETAIL;
            case LORE -> LORE;
            case PLAIN -> Style.EMPTY;
            default -> BODY;
        };
    }

    @Override
    public int getHeight() {
        return row.topPadding() + text.size() * LINE_HEIGHT + (row.line().meter() == null ? 0 : BAR_HEIGHT + 2);
    }

    @Override
    public int getWidth(Font font) {
        return width;
    }

    @Override
    public void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffer) {
        int top = y + row.topPadding();
        for (FormattedCharSequence line : text) {
            font.drawInBatch(line, x + indent, top, 0xFFFFFFFF, true, matrix, buffer,
                    Font.DisplayMode.NORMAL, 0, LIGHT);
            top += LINE_HEIGHT;
        }
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        Marker marker = marker(row.line().role());
        TipMeter meter = row.line().meter();
        if (marker == Marker.NONE && meter == null) return;

        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        int top = y + row.topPadding();
        if (marker != Marker.NONE) {
            drawMarker(graphics, buffer, x + 2, top + 4, marker);
        }
        if (meter != null) {
            drawMeter(graphics, buffer, x + indent, top + text.size() * LINE_HEIGHT, meterWidth, meter);
        }
        ((GuiGraphicsAccessor) graphics).callFlushIfUnmanaged();
    }

    private static void drawMarker(GuiGraphics graphics, VertexConsumer buffer, int x, int centerY, Marker marker) {
        int top = centerY - marker.rows.length / 2;
        for (int row = 0; row < marker.rows.length; row++) {
            String pixels = marker.rows[row];
            int left = x + (7 - pixels.length()) / 2;
            for (int start = 0; start < pixels.length();) {
                char ink = pixels.charAt(start);
                int end = start + 1;
                while (end < pixels.length() && pixels.charAt(end) == ink) end++;
                if (ink != '.') {
                    int color = ink == '+' ? 0xFFFFFF55 : marker.color;
                    RenderUtil.fillHorizontalGradient(graphics, buffer, left + start, top + row, left + end,
                            top + row + 1, 0, color, color);
                }
                start = end;
            }
        }
    }

    private static void drawMeter(GuiGraphics graphics, VertexConsumer buffer, int x, int y, int width,
                                  TipMeter meter) {
        RenderUtil.fillHorizontalGradient(graphics, buffer, x, y, x + width, y + BAR_HEIGHT, 0,
                0xFF211C29, 0xFF2C2C39);
        int innerWidth = width - 2;
        if (innerWidth <= 0) return;
        double total = 0.0;
        int offset = 0;
        for (int i = 0; i < meter.size() && offset < innerWidth; i++) {
            total = Math.clamp(total + Math.max(0.0, meter.fraction(i)), 0.0, 1.0);
            int end = (int) Math.round(total * innerWidth);
            if (end > offset) {
                RenderUtil.fillHorizontalGradient(graphics, buffer, x + 1 + offset, y + 1, x + 1 + end,
                        y + BAR_HEIGHT - 1, 0, meter.start(i), meter.end(i));
                offset = end;
            }
        }
    }

    private static Marker marker(TipRole role) {
        return switch (role) {
            case FEATURE -> Marker.DOT;
            case REQUIREMENT -> Marker.ARROW;
            case BONUS -> Marker.PLUS;
            case PENALTY -> Marker.MINUS;
            case WARNING -> Marker.EXCLAMATION;
            case SUPPORTED -> Marker.CHECK;
            case UNSUPPORTED -> Marker.CROSS;
            case KEY, EXPAND -> Marker.KEY;
            case LEFT_CLICK -> Marker.LEFT;
            case RIGHT_CLICK -> Marker.RIGHT;
            case MIDDLE_CLICK -> Marker.MIDDLE;
            default -> Marker.NONE;
        };
    }

    private enum Marker {

        NONE(0),
        DOT(0x8C8C8C, "##", "##"),
        ARROW(0xFFAA00, "##..", ".##.", "..##", "..##", ".##.", "##.."),
        PLUS(0x55FF55, "..##..", "..##..", "######", "######", "..##..", "..##.."),
        MINUS(0xFF5555, "######", "######"),
        EXCLAMATION(0xFF5555, "...#...", "..###..", "..#.#..", ".##.##.", ".##.##.", "#######", "###.###", "#######"),
        CHECK(0x55FF55, "......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."),
        CROSS(0xFF5555, "##..##", ".####.", "..##..", "..##..", ".####.", "##..##"),
        KEY(0xAAAAAA, ".#####.", "#.....#", "#.+++.#", "#.....#", "#######", ".#####."),
        LEFT(0xAAAAAA, ".##.##.", "#++#..#", "#++#..#", "#######", "#.....#", "#.....#", "#.....#", ".#####."),
        RIGHT(0xAAAAAA, ".##.##.", "#..#++#", "#..#++#", "#######", "#.....#", "#.....#", "#.....#", ".#####."),
        MIDDLE(0xAAAAAA, ".##+##.", "#..+..#", "#..+..#", "#######", "#.....#", "#.....#", "#.....#", ".#####.");

        private final int color;
        private final String[] rows;

        Marker(int color, String... rows) {
            this.color = 0xFF000000 | color;
            this.rows = rows;
        }
    }
}
