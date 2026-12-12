package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;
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
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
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
               })
public final class StructureExportPage extends UIElement {

    private final MultiblockOptions options = new MultiblockOptions();
    private final GTLabelElement title = label(6, 7, 180, Component.translatable("item.gtpm.structure_exporter"));
    private final GTLabelElement status = label(6, 0, 180, Component.empty()).setFontSize(8);
    private final GTButtonElement export = action(0, 0, 60, tr("write"), this::write);
    private final GTButtonElement folder = action(0, 0, 60, tr("folder"), this::openFolder);
    private final @Nullable MultiblockMachineDefinition owner;
    private final @Nullable MultiblockInfo info;
    private final ClientMultiblockPreviewElement preview;
    private StructureDefinitionType format = StructureDefinitionType.BINARY_ZSTD;
    private MultiblockLayout layout = MultiblockLayout.fit(Size.of(WIDTH, HEIGHT), false);
    private int index;
    private boolean all;
    private boolean saving;
    private long generation;
    private @Nullable Path saved;
    private @Nullable StructurePreview displayed;
    private int inputTicks;

    public static UI create(@Nullable ResourceLocation machine) {
        var root = new StructureExportPage(machine);
        return UI.of(root, root::resize);
    }

    private StructureExportPage(@Nullable ResourceLocation machine) {
        owner = machine != null && GTRegistries.MACHINES.get(machine) instanceof MultiblockMachineDefinition def ? def :
                null;
        info = owner == null ? null : new MultiblockInfo(owner);
        getStyle().backgroundTexture(GuiTextures.BACKGROUND);
        var empty = new StructurePreview(GTPM.id("structure_exporter"), "export", false,
                ObjectList.of(), ObjectList.of(), ObjectList.of());
        preview = new ClientMultiblockPreviewElement(184, 172, new PreviewVisibility(empty), false);
        export.textStyle(style -> style.textColor(SUCCESS));
        folder.setActive(false);
        addChildren(title, preview, options, status, folder, export);
    }

    private Size resize(Size screen) {
        int width = Math.min(456, screen.getWidth() - 8);
        int height = Math.min(270, screen.getHeight() - 8);
        layout = new MultiblockLayout(width, height - STEP, false, Math.clamp(width / 3, 116, 148));
        layout.placePreview(preview);
        int footer = height - STEP;
        int half = (layout.sidebar() - GAP) / 2;
        UITemplate.setBounds(folder, layout.sideX(), footer, half, ROW);
        UITemplate.setBounds(export, layout.sideX() + half + GAP, footer, layout.sidebar() - half - GAP, ROW);
        UITemplate.setBounds(status, 6, footer + 3, layout.previewWidth() - 4, 10);
        title.getLayout().width(width - 12);
        reload();
        return Size.of(width, height);
    }

    private void reload() {
        generation = StructurePatternRegistry.generation();
        options.begin(layout.sidebar(), false);
        export.setActive(false);
        if (owner == null) {
            preview.setDisplay(false);
            feedback(tr("bind"), DANGER);
        } else {
            try {
                title.setValue(Component.translatable("item.gtpm.structure_exporter").append("  /  ")
                        .append(owner.getBlock().getName()));
                title.getStyle().tooltips(Component.literal(owner.getId().toString()));
                definitionOptions();
            } catch (RuntimeException failure) {
                GTPM.LOGGER.error("Cannot preview structure export for {}", owner.getId(), failure);
                feedback(tr("unavailable", failure.getMessage()), DANGER);
            }
        }
        options.finish(layout.sideX(), layout.top(), layout.contentHeight());
    }

    private void definitionOptions() {
        var order = owner.getStructureOrder();
        String name = order.get(index);
        if (order.size() > 1) {
            options.step(displayName(name), () -> select(-1), () -> select(1), true, true);
            options.toggle(tr("all"), all, () -> {
                all = !all;
                reload();
            });
        }
        options.caption(tr("format"));
        options.pair(Component.literal("JSON"), tr("binary"), format == StructureDefinitionType.BINARY_ZSTD, () -> {
            format = format == StructureDefinitionType.JSON ? StructureDefinitionType.BINARY_ZSTD :
                    StructureDefinitionType.JSON;
            reload();
        }, false);
        var key = new StructurePatternKey(owner.getId(), name);
        boolean available = all ? order.stream().allMatch(id -> source(id) != null) : source(name) != null;
        export.setActive(!saving && available);
        if (!available) feedback(tr("runtime"), DANGER);
        else if (!saving) {
            var path = Component.literal(format.file(Path.of("multiblock"), key).toString().replace('\\', '/'));
            feedback(path, INK);
            status.getStyle().tooltips(tr("path"), path, tr("rules"));
        }
        var resolved = info.resolvePreview().value();
        if (displayed != resolved) {
            displayed = resolved;
            preview.setPreview(resolved);
        }
        var request = info.getStructures().get(name);
        var pattern = owner.getPattern(name);
        options.caption(tr("preview")).getStyle().tooltips(tr("rules"));
        options.toggle(text("casings"), info.isNoHatchMode(), () -> {
            info.setNoHatchMode(!info.isNoHatchMode());
            reload();
        });
        options.parameters(pattern, request.repetitions().toIntArray(), request.choices(), Object2IntMaps.emptyMap(),
                (dimension, value) -> {
                    var current = info.getStructures().get(name);
                    int[] resized = pattern.resizeLayout(current.repetitions().toIntArray(), current.choices(),
                            dimension.index(), value);
                    info.setStructure(new BatchPlanner().normalizeChoices(owner,
                            current.withRepetitions(new IntArrayList(resized))));
                }, (keyName, value) -> {
                    info.setStructure(new BatchPlanner().normalizeChoices(owner, request.withChoice(keyName, value)));
                    reload();
                }, () -> inputTicks = 5);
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
        if (generation != StructurePatternRegistry.generation() ||
                inputTicks > 0 && !options.hasError() && --inputTicks == 0)
            reload();
    }

    private void write() {
        if (saving || owner == null) return;
        if (generation != StructurePatternRegistry.generation()) {
            reload();
            return;
        }
        var definitions = new ObjectArrayList<PatternDefinition>();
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
                GTPM.LOGGER.error("Cannot export {} to {}", owner.getId(), directory, failure);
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
