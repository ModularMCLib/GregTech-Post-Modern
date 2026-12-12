package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.icon;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected;

/** A floating menu owned by the UI root, so the 3D viewport and scrolling panels cannot clip it. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.menu",
               value = {
                       @Variant(id = "actions",
                                source = "Actions",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "操作")),
                       @Variant(id = "select",
                                source = "Selection",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选区操作")),
                       @Variant(id = "inspect",
                                source = "Inspect alternatives",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "查看候选方块")),
                       @Variant(id = "edit",
                                source = "Edit selected blocks",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "编辑所选方块")),
                       @Variant(id = "same",
                                source = "Select same block",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选择同种方块")),
                       @Variant(id = "all",
                                source = "Select all visible",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "全选当前视图")),
                       @Variant(id = "invert",
                                source = "Invert selection",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "反选")),
                       @Variant(id = "clear",
                                source = "Clear selection",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "清空选区")),
                       @Variant(id = "only_layer",
                                source = "Show this layer",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "只看所在层")),
                       @Variant(id = "focus",
                                source = "Focus this structure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦所属结构")),
                       @Variant(id = "help",
                                source = "Drag to select. Right-click for actions.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左键框选，右键打开操作菜单。")),
               })
public final class PreviewMenu extends UIElement {

    private record Page(Component title, Consumer<PreviewMenu> fill, int parentPage) {}

    private record Command(Component text, @Nullable ResourceLocation block, boolean current, boolean submenu,
                           Runnable run) {}

    private final ObjectArrayList<Page> history = new ObjectArrayList<>();
    private final ObjectArrayList<Command> commands = new ObjectArrayList<>();
    private final UIElement panel = new UIElement();
    private int anchorX;
    private int anchorY;
    private int width;
    private int height;
    private boolean closeScreenOnEscape;
    private int currentPage;
    private int lastPage;

    public PreviewMenu() {
        setDisplay(false);
        getStyle().zIndex(500);
        panel.getStyle().backgroundTexture(GuiTextures.BACKGROUND);
        addChild(panel);
        setEnforceFocus(event -> close());
        addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.target == this) {
                close();
                event.stopPropagation();
                event.hasHandler = true;
            }
        });
        addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (event.target != this) {
                if (event.deltaY < 0 && currentPage < lastPage) drawPage(currentPage + 1);
                else if (event.deltaY > 0 && currentPage > 0) drawPage(currentPage - 1);
            }
            event.stopPropagation();
            event.hasHandler = true;
        }, true);
        addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ESCAPE) {
                back();
                event.stopPropagation();
                event.hasHandler = true;
            }
        }, true);
    }

    public static Component text(String key) {
        return Component.translatable("gtpm.multiblock.menu." + key);
    }

    public void open(UIElement source, float x, float y, Component title, Consumer<PreviewMenu> fill) {
        var ui = source.getModularUI();
        if (ui == null) return;
        close();
        var root = ui.ui.rootElement;
        var cursor = root
                .worldToLocalLayoutOffset(source.getWorldMouse(source.getContentX() + x, source.getContentY() + y));
        // The root is centered in item screens. Recipe viewers provide their own local UI dimensions.
        int left = -Math.round(root.getPositionX());
        int top = -Math.round(root.getPositionY());
        width = ui.getScreenWidth();
        height = ui.getScreenHeight();
        anchorX = Math.round(cursor.x) - left;
        anchorY = Math.round(cursor.y) - top;
        UITemplate.setBounds(this, left, top, width, height);
        root.addChild(this);
        // Vanilla handles Esc before dispatching a key press to the focused widget.
        closeScreenOnEscape = ui.shouldCloseOnEsc();
        ui.shouldCloseOnEsc(false);
        setDisplay(true);
        enter(title, fill);
        focus();
    }

    public void close() {
        var root = getParent();
        if (root == null) return;
        var ui = getModularUI();
        if (ui != null) ui.shouldCloseOnEsc(closeScreenOnEscape);
        setDisplay(false);
        root.removeChild(this);
        history.clear();
        commands.clear();
        panel.clearAllChildren();
    }

    public void item(Component label, Runnable run) {
        item(label, null, false, run);
    }

    public void item(Component label, @Nullable ResourceLocation block, boolean current, Runnable run) {
        commands.add(new Command(label, block, current, false, () -> {
            close();
            run.run();
        }));
    }

    public void toggle(Component label, boolean enabled, Runnable run) {
        item(MultiblockWidgets.text("toggle", label, MultiblockWidgets.text(enabled ? "on" : "off")), null, enabled,
                run);
    }

    public void more(Component label, Consumer<PreviewMenu> fill) {
        commands.add(new Command(label, null, false, true, () -> enter(label, fill)));
    }

    private void enter(Component title, Consumer<PreviewMenu> fill) {
        history.push(new Page(title, fill, currentPage));
        populate(0);
    }

    private void back() {
        if (history.size() < 2) close();
        else populate(history.pop().parentPage());
    }

    private void populate(int page) {
        commands.clear();
        history.top().fill().accept(this);
        drawPage(page);
    }

    private void drawPage(int page) {
        panel.clearAllChildren();
        var font = Minecraft.getInstance().font;
        int span = Math.max(104, font.width(history.top().title()) + STEP + 3 * GAP);
        for (var entry : commands) {
            int iconWidth = entry.block() != null || entry.submenu() ? 2 * STEP : 0;
            span = Math.max(span, font.width(entry.text()) + 4 * GAP + iconWidth);
        }
        span = Math.min(span, width - 2 * GAP);
        int capacity = Math.max(2, (height - 3 * GAP) / STEP - 1);
        boolean paged = commands.size() > capacity;
        // Keep the panel and its navigation buttons still when the final page is shorter.
        if (paged) {
            int pages = Math.ceilDiv(commands.size(), capacity - 1);
            capacity = Math.ceilDiv(commands.size(), pages);
        }
        lastPage = paged ? (commands.size() - 1) / capacity : 0;
        currentPage = Math.clamp(page, 0, lastPage);
        int start = currentPage * capacity;
        int end = Math.min(start + capacity, commands.size());
        int size = (paged ? capacity + 2 : end + 1) * STEP + GAP;
        UITemplate.setBounds(panel, place(anchorX, span, width), place(anchorY, size, height), span, size);
        int inner = span - 2 * GAP;
        var title = label(GAP + 2, GAP + 3, inner - STEP - 2, history.top().title());
        title.setAllowHitTest(false);
        panel.addChild(title);
        var back = action(span - STEP, GAP, ROW, Component.empty(), this::back);
        back.getStyle().tooltips(new String[0]);
        panel.addChild(icon(back, history.size() > 1 ? GuiTextures.BUTTON_LEFT : GuiTextures.CLOSE_ICON));
        int y = GAP + STEP;
        for (int i = start; i < end; i++, y += STEP) {
            var entry = commands.get(i);
            var button = row(GAP, y, inner, entry.text(), entry.run());
            if (entry.current()) selected(button, true);
            if (entry.submenu()) {
                button.getLayout().paddingHorizontal(ROW);
                var arrow = new GTImageElement(inner - ROW, 2, ROW - 4, ROW - 4, GuiTextures.BUTTON_RIGHT);
                arrow.setAllowHitTest(false);
                button.addChild(arrow);
            } else if (entry.block() != null) {
                var block = BuiltInRegistries.BLOCK.get(entry.block());
                button.getLayout().paddingLeft(STEP).paddingRight(STEP);
                button.textStyle(style -> style.textAlignHorizontal(Horizontal.LEFT));
                button.getStyle().tooltips(block.getName(), Component.literal(entry.block().toString()));
                var item = new GTImageElement(1, 1, ROW - 2, ROW - 2,
                        new ItemStackTexture(block.asItem().getDefaultInstance()));
                item.setAllowHitTest(false);
                button.addChild(item);
                if (entry.current()) {
                    var check = new GTImageElement(inner - ROW, 1, ROW - 2, ROW - 2, GuiTextures.BUTTON_CHECK);
                    check.setAllowHitTest(false);
                    button.addChild(check);
                }
            }
        }
        if (paged) {
            int bottom = size - STEP;
            var previous = row(GAP, bottom, ROW, Component.empty(), () -> drawPage(currentPage - 1));
            var next = row(span - STEP, bottom, ROW, Component.empty(), () -> drawPage(currentPage + 1));
            icon(previous, GuiTextures.BUTTON_LEFT).setActive(currentPage > 0);
            icon(next, GuiTextures.BUTTON_RIGHT).setActive(currentPage < lastPage);
            var counter = label(GAP + STEP, bottom + 3, inner - STEP * 2,
                    Component.literal((currentPage + 1) + " / " + (lastPage + 1)));
            counter.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER));
            counter.setAllowHitTest(false);
            panel.addChild(counter);
        }
    }

    private static int place(int cursor, int size, int extent) {
        int start = cursor + size + 2 * GAP <= extent ? cursor + GAP : cursor - size - GAP;
        return Math.clamp(start, GAP, Math.max(GAP, extent - size - GAP));
    }

    private GTButtonElement row(int x, int y, int span, Component label, Runnable command) {
        var button = action(x, y, span, label, command);
        if (Minecraft.getInstance().font.width(label) + 10 <= span) button.getStyle().tooltips(new String[0]);
        panel.addChild(button);
        return button;
    }
}
