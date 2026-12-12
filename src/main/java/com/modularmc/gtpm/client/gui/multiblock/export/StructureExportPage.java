package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry;
import com.modularmc.gtpm.client.gui.multiblock.editor.PatternEditor;
import com.modularmc.gtpm.client.gui.multiblock.selection.SpaceView;
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior.Selection;
import com.modularmc.gtpm.data.pattern.StructureCache;
import com.modularmc.gtpm.data.pattern.StructureDefinitionType;
import com.modularmc.gtpm.data.pattern.StructurePatternKey;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMaps;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;

/** A client-only workspace. Changing the preview never bakes the selected size into an exported definition. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.export",
               value = {
                       @Variant(id = "scan",
                                source = "Scan area",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选区扫描")),
                       @Variant(id = "rescan",
                                source = "Scan again",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重新扫描")),
                       @Variant(id = "anchor",
                                source = "Controller  %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "主机  %s")),
                       @Variant(id = "blocks",
                                source = "%s blocks · %s states",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s 个方块 · %s 种状态")),
                       @Variant(id = "snapshot",
                                source = "Saves block states, without inventories. Empty cells accept anything by default.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "记录方块状态，不含容器内容。空位默认任意，可指定必须空气。")),
                       @Variant(id = "ready",
                                source = "Select the source above to begin.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "从上方选择要导出的来源。")),
                       @Variant(id = "markers",
                                source = "A  %s   /   B  %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "A  %s   /   B  %s")),
                       @Variant(id = "select_help",
                                source = "Sneak-right-click two opposite corners. Include the controller, then right-click in the air.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "潜行右键两个对角方块，将主机包含在选区内，再对空右键打开。")),
                       @Variant(id = "definition",
                                source = "Definition",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "主机定义")),
                       @Variant(id = "format",
                                source = "File format",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "导出格式")),
                       @Variant(id = "binary",
                                source = "Binary",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "二进制")),
                       @Variant(id = "write",
                                source = "Export",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "导出")),
                       @Variant(id = "folder",
                                source = "Folder",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "打开目录")),
                       @Variant(id = "saving",
                                source = "Saving…",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "正在写入…")),
                       @Variant(id = "saved",
                                source = "Saved %s file(s)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已保存 %s 个文件")),
                       @Variant(id = "all",
                                source = "All structures",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "全部结构")),
                       @Variant(id = "preview",
                                source = "Preview only",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "预览参数")),
                       @Variant(id = "rules",
                                source = "Exports all branches and dynamic rules.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "导出完整定义，保留所有分支和动态规则。")),
                       @Variant(id = "runtime",
                                source = "Runtime-only predicates cannot be exported. Scan the built structure instead.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "运行时谓词无法导出，可改用选区扫描。")),
                       @Variant(id = "failed",
                                source = "Export failed. %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "导出失败。%s")),
                       @Variant(id = "unavailable",
                                source = "Preview unavailable. %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "预览不可用。%s")),
                       @Variant(id = "path",
                                source = "Path inside the export folder",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "导出目录下的相对路径")),
                       @Variant(id = "restore",
                                source = "Restore last draft",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "恢复上次草稿")),
                       @Variant(id = "restore_tip",
                                source = "Restore the last applied rules and preview for this unchanged scan in the current world.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "恢复本次进入世界后为同一选区应用的规则和预览参数。")),
                       @Variant(id = "preview_size",
                                source = "Preview  %s × %s × %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "当前预览  %s × %s × %s")),
                       @Variant(id = "size_hint",
                                source = "Width × height × depth. Original scan below.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "宽 × 高 × 深。下方为原始选区统计。")),
               })
public final class StructureExportPage extends UIElement {

    private final MultiblockOptions options = new MultiblockOptions();
    private final GTLabelElement title = label(6, 7, 180, Component.translatable("item.gtpm.structure_exporter"));
    private final GTLabelElement status = label(6, 0, 180, Component.empty()).setFontSize(8);
    private final GTButtonElement export = action(0, 0, 60, tr("write"), this::write);
    private final GTButtonElement folder = action(0, 0, 60, tr("folder"), this::openFolder);
    private final Selection selection;
    private final boolean bound;
    private final GTButtonElement scanTab = action(0, 0, 56, tr("scan"), () -> switchTab(true));
    private final GTButtonElement definitionTab = action(0, 0, 56, tr("definition"), () -> switchTab(false));
    private final GTLabelElement guide = label(0, 0, 180, Component.empty()).setTextWrap(TextWrap.WRAP)
            .setTextAlignHorizontal(Horizontal.CENTER).setTextColor(0xffffffff).setTextShadow(true);
    private @Nullable MultiblockMachineDefinition owner;
    private @Nullable MultiblockInfo info;
    private @Nullable StructureScan scan;
    private @Nullable DraftPreview draft;
    private boolean scanning;
    private @Nullable PatternEditor editor;
    private boolean editing;
    private int confirmTicks;
    private final ClientMultiblockPreviewElement preview;
    private StructureDefinitionType format = StructureDefinitionType.BINARY_ZSTD;
    private MultiblockLayout layout = MultiblockLayout.fit(Size.of(WIDTH, HEIGHT), false);
    private int index;
    private boolean all;
    private boolean saving;
    private long generation;
    private @Nullable Path saved;
    private final SpaceView spaces;
    private int inputTicks;
    private @Nullable StructureRequest pendingSize;

    public static UI create(@Nullable ResourceLocation machine, Selection selection) {
        var root = new StructureExportPage(machine, selection);
        return UI.of(root, root::resize);
    }

    private StructureExportPage(@Nullable ResourceLocation machine, Selection selection) {
        this.selection = selection;
        setOverflowVisible(true);
        scanning = selection.scanSelected() || machine == null;
        owner = machine != null && GTRegistries.MACHINES.get(machine) instanceof MultiblockMachineDefinition def ? def :
                null;
        bound = owner != null;
        info = owner == null ? null : new MultiblockInfo(owner);
        getStyle().backgroundTexture(GuiTextures.BACKGROUND);
        var empty = new StructurePreview(GTPM.id("structure_exporter"), "export", false,
                ObjectList.of(), ObjectList.of(), ObjectList.of());
        preview = new ClientMultiblockPreviewElement(184, 172, new PreviewVisibility(empty), false);
        spaces = new SpaceView(preview, empty);
        preview.setOnSelectionChanged(() -> {
            if (editing) editor.followSelection();
        });
        preview.setActions(menu -> {
            if (scanning && !saving && draft != null && scan != null)
                editor().actions(menu, this::revealEditor);
            spaces.actions(menu);
        });
        export.textStyle(style -> style.textColor(SUCCESS));
        folder.setActive(false);
        guide.getStyle().backgroundTexture(GuiTextures.BACKGROUND_INVERSE);
        guide.getLayout().paddingAll(10);
        addChildren(title, scanTab, definitionTab, preview, guide, options, status, folder, export);
    }

    private Size resize(Size screen) {
        int width = Math.min(456, screen.getWidth() - 8);
        int height = Math.min(270, screen.getHeight() - 8);
        place(width, height);
        reload();
        return Size.of(width, height);
    }

    private void place(int width, int height) {
        int sidebar = editing ? Math.min(width - 188, 192) : Math.clamp(width / 3, 116, 148);
        layout = new MultiblockLayout(width, height - STEP, false, sidebar);
        layout.placePreview(preview, true, 0);
        spaces.resize(layout.previewWidth(), layout.contentHeight());
        if (editing) {
            editor.resize(layout);
            return;
        }
        int footer = height - STEP;
        int half = (layout.sidebar() - GAP) / 2;
        UITemplate.setBounds(folder, layout.sideX(), footer, half, ROW);
        UITemplate.setBounds(export, layout.sideX() + half + GAP, footer, layout.sidebar() - half - GAP, ROW);
        UITemplate.setBounds(status, 6, footer + 3, layout.previewWidth() - 4, 10);
        UITemplate.setBounds(scanTab, layout.sideX(), GAP, half, ROW);
        UITemplate.setBounds(definitionTab, layout.sideX() + half + GAP, GAP, layout.sidebar() - half - GAP, ROW);
        UITemplate.setBounds(guide, GAP, layout.top(), layout.previewWidth(), layout.contentHeight());
        title.getLayout().width(layout.previewWidth() - 4);
    }

    private PatternEditor editor() {
        if (editor == null) {
            editor = new PatternEditor(scan.definition(), draft.definition(), preview,
                    () -> draft.locate(scan, preview.selectedCells()), definition -> {
                        DraftGeometry.validate(definition, StructureScan.MAX_CELLS);
                        var resolved = DraftPreview.compile(scan, definition, draft);
                        showPreview(resolved.preview());
                        draft = resolved;
                        RecentScanDraft.remember(scan, draft);
                    }, () -> {
                        if (editing) setEditing(false);
                        reload();
                    });
            editor.setDisplay(false);
            addChild(editor);
        }
        return editor;
    }

    private void revealEditor() {
        if (!editing) setEditing(true);
    }

    private void edit() {
        if (!scanning || saving || draft == null || scan == null) return;
        var current = editor();
        revealEditor();
        current.pick(draft.locate(scan, preview.selectedCells()));
    }

    private void setEditing(boolean active) {
        editing = active;
        inputTicks = 0;
        pendingSize = null;
        confirmTicks = 0;
        for (var element : ObjectList.of(title, scanTab, definitionTab, options, status, folder, export))
            element.setDisplay(!active);
        editor.setDisplay(active);
        place(layout.width(), layout.height() + STEP);
    }

    private void switchTab(boolean scanMode) {
        if (scanning == scanMode || saving) return;
        preview.clearSelection();
        scanning = scanMode;
        inputTicks = 0;
        confirmTicks = 0;
        options.verticalScroller.setNormalizedValue(0);
        reload();
    }

    private void reload() {
        generation = StructurePatternRegistry.generation();
        pendingSize = null;
        inputTicks = 0;
        if (editing) {
            try {
                refreshDraft();
                showPreview(draft.preview());
                return;
            } catch (RuntimeException failure) {
                GTPM.LOGGER.error("Cannot restore structure editor for {}", selection, failure);
                setEditing(false);
            }
        }
        options.begin(layout.sidebar(), false);
        tab(scanTab, scanning);
        tab(definitionTab, !scanning);
        export.setActive(false);
        var heading = Component.translatable("item.gtpm.structure_exporter");
        title.setValue(heading);
        title.getStyle().tooltips(heading);
        guide.setDisplay(false);
        preview.setDisplay(true);
        try {
            if (scanning) scanOptions();
            else if (owner == null) showGuide(tr("bind"));
            else definitionOptions();
        } catch (IllegalArgumentException failure) {
            showGuide(Component.literal(failure.getMessage() == null ? failure.toString() : failure.getMessage()));
        } catch (RuntimeException failure) {
            GTPM.LOGGER.error("Cannot preview structure export for {}", selection, failure);
            showGuide(tr("unavailable", failure.toString()));
        }
        options.finish(layout.sideX(), layout.top(), layout.contentHeight());
    }

    private void showGuide(Component message) {
        preview.setDisplay(false);
        guide.setDisplay(true);
        guide.setValue(message);
        guide.getStyle().tooltips(message);
        export.setActive(false);
        feedback(tr("ready"), INK);
    }

    private void heading(MultiblockMachineDefinition machine) {
        title.setValue(Component.translatable("item.gtpm.structure_exporter").append("  /  ")
                .append(machine.getBlock().getName()));
        title.getStyle().tooltips(Component.literal(machine.getId().toString()));
    }

    private void scanOptions() {
        if (selection.first() == null || selection.second() == null) {
            options.caption(tr("scan"));
            if (selection.first() != null)
                options.caption(Component.literal("A  " + selection.first().toShortString()));
            showGuide(tr("select_help"));
            return;
        }
        options.row(confirmTicks > 0 ? Component.translatable("gtpm.multiblock.editor.confirm_scan") : tr("rescan"),
                this::rescan).getStyle().tooltips(tr("markers", selection.first().toShortString(),
                        selection.second().toShortString()));
        if (scan == null) scan = StructureScan.capture(Minecraft.getInstance().level, selection);
        if (!bound && owner != scan.owner()) {
            owner = scan.owner();
            info = new MultiblockInfo(owner);
            index = 0;
            all = false;
        }
        refreshDraft();
        heading(scan.owner());
        options.caption(tr("anchor", scan.origin().toShortString()));
        var original = tr("blocks", scan.blocks(), scan.definition().getPredicates().size());
        boolean adjustable = false;
        if (editor != null && editor.modified()) {
            var pattern = draft.pattern();
            var request = draft.request();
            var expanded = pattern.expandLayout(request.repetitions().toIntArray(), request.choices());
            options.caption(tr("preview_size", expanded.size(PatternAxis.WIDTH), expanded.size(PatternAxis.HEIGHT),
                    expanded.size(PatternAxis.DEPTH))).getStyle().tooltips(tr("size_hint"), original, tr("rules"));
            adjustable = !pattern.getMeasurements().isEmpty() || !pattern.getChoiceDescriptors().isEmpty() ||
                    !expanded.getModuleChoices().isEmpty() ||
                    pattern.getRepeatDescriptors().stream().anyMatch(repeat -> repeat.minimum() != repeat.maximum());
        } else options.caption(original).getStyle().tooltips(tr("snapshot"));
        options.row(Component.translatable("gtpm.multiblock.editor.edit"), this::edit)
                .getStyle().tooltips(Component.translatable("gtpm.multiblock.editor.pick"));
        if (editor == null || !editor.modified()) {
            var recent = RecentScanDraft.find(scan);
            if (recent != null)
                options.row(tr("restore"), () -> restore(recent)).getStyle().tooltips(tr("restore_tip"));
        }
        formatOptions(draft.definition().getKey(), true);
        showPreview(draft.preview());
        if (adjustable) {
            options.caption(tr("preview")).getStyle().tooltips(tr("rules"));
            previewOptions(draft.pattern(), draft.request());
        }
    }

    private void restore(RecentScanDraft recent) {
        if (saving || scan == null || RecentScanDraft.find(scan) != recent) return;
        try {
            var restored = DraftPreview.restore(scan, recent);
            showPreview(restored.preview());
            if (editor != null) {
                removeChild(editor);
                editor = null;
            }
            draft = restored;
            preview.clearSelection();
            edit();
        } catch (RuntimeException failure) {
            GTPM.LOGGER.warn("Cannot restore scan draft for {}", selection, failure);
            feedback(tr("unavailable", failure.getMessage()), DANGER);
        }
    }

    private void refreshDraft() {
        if (draft == null || draft.generation() != generation) {
            var source = editor == null ? scan.definition() : editor.definition();
            draft = DraftPreview.compile(scan, source, draft);
        }
    }

    private void rescan() {
        if (saving) return;
        if (editor != null && editor.modified() && confirmTicks == 0) {
            confirmTicks = 60;
            reload();
            return;
        }
        try {
            var captured = StructureScan.capture(Minecraft.getInstance().level, selection);
            var resolved = DraftPreview.compile(captured, captured.definition());
            if (scan != null && editor != null && editor.modified()) RecentScanDraft.discard(scan);
            preview.clearSelection();
            scan = captured;
            draft = resolved;
            if (editor != null) {
                removeChild(editor);
                editor = null;
            }
            confirmTicks = 0;
            reload();
        } catch (RuntimeException failure) {
            feedback(tr("unavailable", failure.getMessage()), DANGER);
        }
    }

    private void showPreview(StructurePreview resolved) {
        spaces.show(resolved, scanning);
    }

    private void formatOptions(StructurePatternKey key, boolean available) {
        options.caption(tr("format"));
        options.pair(Component.literal("JSON"), tr("binary"), format == StructureDefinitionType.BINARY_ZSTD, () -> {
            format = format == StructureDefinitionType.JSON ? StructureDefinitionType.BINARY_ZSTD :
                    StructureDefinitionType.JSON;
            reload();
        }, false);
        export.setActive(!saving && available);
        if (!available) feedback(tr("runtime"), DANGER);
        else if (!saving) {
            var path = Component.literal(format.file(Path.of("multiblock"), key).toString().replace('\\', '/'));
            feedback(path, INK);
            boolean snapshot = scanning && (editor == null || !editor.modified());
            status.getStyle().tooltips(tr("path"), path, tr(snapshot ? "snapshot" : "rules"));
        }
    }

    private void definitionOptions() {
        heading(owner);
        var order = owner.getStructureOrder();
        String name = order.get(index);
        if (order.size() > 1) {
            options.step(displayName(name), () -> select(-1), () -> select(1), true, true);
            options.toggle(tr("all"), all, () -> {
                all = !all;
                reload();
            });
        }
        formatOptions(new StructurePatternKey(owner.getId(), name),
                all ? order.stream().allMatch(id -> source(id) != null) : source(name) != null);
        showPreview(info.resolvePreview().value());
        var request = info.getStructures().get(name);
        var pattern = owner.getPattern(name);
        options.caption(tr("preview")).getStyle().tooltips(tr("rules"));
        options.casings(info.isNoHatchMode(), () -> {
            info.setNoHatchMode(!info.isNoHatchMode());
            reload();
        });
        previewOptions(pattern, request);
    }

    private void previewOptions(MultiBlockPattern pattern, StructureRequest request) {
        options.parameters(pattern, request.repetitions().toIntArray(), request.choices(), Reference2IntMaps.emptyMap(),
                (dimension, value) -> {
                    var current = pendingSize == null ? request : pendingSize;
                    int[] resized = pattern.resizeLayout(current.repetitions().toIntArray(), current.choices(),
                            dimension.index(), value);
                    pendingSize = current.withRepetitions(IntArrayList.wrap(resized));
                }, (key, value) -> {
                    var current = pendingSize == null ? request : pendingSize;
                    updatePreview(current.withChoice(key, value));
                }, () -> inputTicks = 5);
    }

    private void updatePreview(StructureRequest options) {
        try {
            if (scanning) {
                draft = draft.withOptions(scan, options);
                RecentScanDraft.remember(scan, draft);
            } else info.setStructure(BatchPlanner.normalizeChoices(owner.getPattern(options.structureName()), options));
        } catch (RuntimeException failure) {
            reload();
            feedback(tr("unavailable", failure.getMessage()), DANGER);
            return;
        }
        reload();
    }

    private @Nullable PatternDefinition source(String name) {
        // Compiled resource patterns have Java controller predicates injected. Export the pristine source.
        var key = new StructurePatternKey(owner.getId(), name);
        var resource = StructureCache.getPatternDefinition(key);
        if (resource != null) return resource;
        var declared = owner.getPattern(name).getSourceDefinition();
        if (!declared.getKey().equals(key) || declared.getPredicates().values().stream().anyMatch(
                predicate -> predicate.getType().equals("java") || predicate.getType().equals("gtpm:java")))
            return null;
        return declared;
    }

    private void select(int delta) {
        var order = owner.getStructureOrder();
        index = Math.floorMod(index + delta, order.size());
        for (String name : order) info.setIncluded(name, false);
        info.setIncluded(order.get(index), true);
        reload();
    }

    @Override
    public void screenTick() {
        super.screenTick();
        if (generation != StructurePatternRegistry.generation()) {
            reload();
        } else if (confirmTicks > 0 && --confirmTicks == 0) reload();
        else if (inputTicks > 0 && !options.hasError() && --inputTicks == 0 && pendingSize != null)
            updatePreview(pendingSize);
    }

    private void write() {
        if (saving) return;
        if (generation != StructurePatternRegistry.generation()) {
            reload();
            return;
        }
        var definitions = new ObjectArrayList<PatternDefinition>();
        if (scanning) {
            if (draft == null) return;
            definitions.add(draft.definition());
        } else {
            if (owner == null) return;
            var order = owner.getStructureOrder();
            for (String name : order) {
                if (!all && !name.equals(order.get(index))) continue;
                var source = source(name);
                if (source == null) {
                    feedback(tr("runtime"), DANGER);
                    return;
                }
                definitions.add(source);
            }
        }
        saving = true;
        export.setActive(false);
        feedback(tr("saving"), INK);
        var target = format;
        var directory = GTPM.GTCEU_FOLDER.resolve("exports");
        CompletableFuture.supplyAsync(() -> {
            try {
                return StructureExportFiles.write(directory, target, definitions);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }, Util.ioPool()).whenCompleteAsync((path, failure) -> {
            saving = false;
            if (getModularUI() == null || getModularUI().isRemoved()) {
                if (failure != null) GTPM.LOGGER.error("Cannot export structures to {}", directory, failure);
                return;
            }
            reload();
            if (failure != null) {
                GTPM.LOGGER.error("Cannot export {} to {}", definitions.getFirst().getKey(), directory, failure);
                var cause = failure.getCause() == null ? failure : failure.getCause();
                feedback(tr("failed", cause.getMessage()), DANGER);
            } else {
                saved = path;
                folder.setActive(true);
                folder.getStyle().tooltips(Component.literal(path.toString()));
                feedback(tr("saved", definitions.size()), SUCCESS);
            }
        }, Minecraft.getInstance());
    }

    private void openFolder() {
        if (saved != null) Util.getPlatform().openPath(saved);
    }

    private void feedback(Component message, int color) {
        status.setValue(message).setTextColor(color);
        status.getStyle().tooltips(message);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gtpm.multiblock.export." + key, args);
    }
}
