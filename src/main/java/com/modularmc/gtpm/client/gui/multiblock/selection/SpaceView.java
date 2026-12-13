package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Cell;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;

/** Isolate a scan's voids for picking. The glass markers only exist in the client preview level. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.spaces",
               value = {
                       @Variant(id = "show",
                                source = "Voids",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "空位")),
                       @Variant(id = "hide",
                                source = "Solid",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "实体")),
                       @Variant(id = "hint",
                                source = "Isolate empty cells for selection. White accepts anything. Blue requires air.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "单独显示空位，可分层框选。白色为任意，蓝色为必须空气。")),
                       @Variant(id = "legend",
                                source = "White · Any %s     Blue · Air %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "白 · 任意 %s    蓝 · 必须空气 %s")),
                       @Variant(id = "open",
                                source = "Show empty cells",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "显示空位")),
                       @Variant(id = "close",
                                source = "Show blocks",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "返回实体视图")),
                       @Variant(id = "same",
                                source = "Select same void rule",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选择相同空位规则")),
               })
public final class SpaceView {

    private static final MultiblockBlockInfo ANY = new MultiblockBlockInfo(Blocks.WHITE_STAINED_GLASS);
    private static final MultiblockBlockInfo AIR = new MultiblockBlockInfo(Blocks.LIGHT_BLUE_STAINED_GLASS);

    private final ClientMultiblockPreviewElement preview;
    private final GTButtonElement toggle = action(82, 4, 28, textFor("show"), this::toggle);
    private final GTLabelElement legend = label(0, 0, 1, Component.empty()).setFontSize(8).setTextColor(0xffffffff)
            .setTextShadow(true);
    private StructurePreview source;
    private @Nullable StructurePreview spaces;
    private boolean active;
    private TemplateLinks links = TemplateLinks.EMPTY;

    public SpaceView(ClientMultiblockPreviewElement preview, StructurePreview empty) {
        this.preview = preview;
        this.source = empty;
        toggle.setDisplay(false);
        legend.setDisplay(false);
        preview.addChildren(toggle, legend);
    }

    public void resize(int width, int height) {
        UITemplate.setBounds(legend, 7, height - 17, width - 14, 10);
    }

    public void show(StructurePreview resolved, boolean scanning, TemplateLinks links) {
        if (source == resolved && this.links == links) return;
        this.links = links;
        source = resolved;
        spaces = null;
        if (scanning) {
            int any = 0;
            var cells = new ObjectArrayList<Cell>();
            for (var cell : resolved.cells()) {
                if (!cell.renderState().isAir()) continue;
                cells.add(cell);
                if (unrestricted(cell)) any++;
            }
            if (!cells.isEmpty()) {
                spaces = new StructurePreview(resolved.definitionId(), resolved.fingerprint(), false,
                        resolved.structures(),
                        cells, ObjectList.of());
                var counts = textFor("legend", any, cells.size() - any);
                legend.setValue(counts);
                legend.getStyle().tooltips(counts, textFor("hint"));
                toggle.getStyle().tooltips(textFor("hint"), counts);
            }
        }
        toggle.setDisplay(spaces != null);
        display(active ? spaces : null);
    }

    public void actions(PreviewMenu menu) {
        if (spaces != null && toggle.isActive()) menu.item(textFor(active ? "close" : "open"), this::toggle);
    }

    private void toggle() {
        display(active ? null : spaces);
    }

    private void display(@Nullable StructurePreview markers) {
        active = markers != null;
        toggle.setText(textFor(active ? "hide" : "show"));
        selected(toggle, active);
        legend.setDisplay(active);
        preview.setPreview(markers != null ? markers : source, active, links);
    }

    public static boolean unrestricted(Cell cell) {
        return cell.representative().action() == CellAction.IGNORE_ANY;
    }

    public static MultiblockBlockInfo marker(Cell cell) {
        return unrestricted(cell) ? ANY : AIR;
    }

    public static Component labelFor(Cell cell) {
        return Component.translatable(unrestricted(cell) ? "gtpm.multiblock.editor.any" : "gtpm.multiblock.editor.air");
    }

    public static Component textFor(String key, Object... args) {
        return Component.translatable("gtpm.multiblock.spaces." + key, args);
    }
}
