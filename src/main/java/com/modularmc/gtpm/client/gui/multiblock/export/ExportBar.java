package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.data.pattern.StructureDefinitionType;
import com.modularmc.gtpm.data.pattern.StructurePatternKey;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;
import static com.modularmc.gtpm.client.gui.multiblock.export.StructureExportPage.tr;

/** Keep the chosen encoding, file destination and write action in view while the scene is expanded. */
@NullMarked
final class ExportBar extends UIElement {

    private final GTButtonElement json = action(0, 0, 40, Component.literal("JSON"),
            () -> choose(StructureDefinitionType.JSON));
    private final GTButtonElement binary = action(0, 0, 48, tr("binary"),
            () -> choose(StructureDefinitionType.BINARY_ZSTD));
    private final GTLabelElement status = label(0, 0, 180, Component.empty()).setFontSize(8);
    private final GTButtonElement folder = action(0, 0, 56, tr("folder"), this::openFolder);
    private final GTButtonElement export;
    private StructureDefinitionType format = StructureDefinitionType.BINARY_ZSTD;
    private @Nullable Path saved;
    private @Nullable StructurePatternKey key;
    private boolean snapshot;
    private int statusWidth;
    private int fullWidth;
    private int left;

    ExportBar(Runnable write) {
        export = action(0, 0, 56, tr("write"), write);
        export.textStyle(style -> style.textColor(SUCCESS));
        folder.setActive(false);
        json.getStyle().tooltips(tr("format"), Component.literal("JSON  ·  .json"));
        binary.getStyle().tooltips(tr("format"), tr("binary").copy().append("  ·  .bin.zst"));
        addChildren(json, binary, status, folder, export);
        disable();
    }

    void place(MultiblockLayout layout) {
        UITemplate.setBounds(this, 0, layout.height(), layout.width(), ROW);
        int actionWidth = Math.clamp(layout.width() / 7, 48, 64);
        fullWidth = layout.width();
        left = GAP;
        UITemplate.setBounds(json, left, 0, 40, ROW);
        UITemplate.setBounds(binary, left + 40 + GAP, 0, 48, ROW);
        left += 40 + 48 + 2 * GAP + 2;
        int right = layout.right() - 2 * actionWidth - GAP;
        UITemplate.setBounds(folder, right, 0, actionWidth, ROW);
        UITemplate.setBounds(export, right + actionWidth + GAP, 0, actionWidth, ROW);
        statusWidth = right - left - GAP;
        arrangeActions();
    }

    private void arrangeActions() {
        boolean ready = key != null;
        json.setDisplay(ready);
        binary.setDisplay(ready);
        export.setDisplay(ready);
        folder.setDisplay(ready || saved != null);
        int width = saved == null ? fullWidth - 2 * GAP : left + statusWidth - GAP;
        UITemplate.setBounds(status, ready ? left : GAP, 3, ready ? statusWidth : width, 10);
    }

    StructureDefinitionType format() {
        return format;
    }

    void disable() {
        key = null;
        setAvailable(false);
    }

    private void setAvailable(boolean available) {
        if (fullWidth > 0) arrangeActions();
        boolean asJson = format == StructureDefinitionType.JSON;
        selected(json, asJson);
        selected(binary, !asJson);
        json.setActive(available && !asJson);
        binary.setActive(available && asJson);
        export.setActive(available);
    }

    void destination(StructurePatternKey key, boolean snapshot, boolean saving) {
        this.key = key;
        this.snapshot = snapshot;
        setAvailable(!saving);
        if (saving) feedback(tr("saving"), INK);
        else {
            var file = format.file(Path.of("multiblock"), key);
            var path = Component.literal(file.toString().replace('\\', '/'));
            var shortName = Component.literal(file.getFileName().toString());
            feedback(Minecraft.getInstance().font.width(path) * 8 / 9 <= statusWidth ? path : shortName, INK);
            status.getStyle().tooltips(tr("path"), path, tr(snapshot ? "snapshot" : "rules"));
        }
    }

    private void choose(StructureDefinitionType value) {
        if (key == null) return;
        format = value;
        destination(key, snapshot, false);
    }

    void saving() {
        setAvailable(false);
        feedback(tr("saving"), INK);
    }

    void saved(Path path, int count) {
        saved = path;
        folder.setActive(true);
        arrangeActions();
        folder.getStyle().tooltips(Component.literal(path.toString()));
        feedback(tr("saved", count), SUCCESS);
    }

    private void openFolder() {
        if (saved != null) Util.getPlatform().openPath(saved);
    }

    void feedback(Component message, int color) {
        status.setValue(message).setTextColor(color);
        status.getStyle().tooltips(message);
    }
}
