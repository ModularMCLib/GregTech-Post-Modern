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

    private record Page(Component title, Consumer<PreviewMenu> fill) {}

    private record Command(Component text, @Nullable ResourceLocation block, boolean current, Runnable run) {}

    private final ObjectArrayList<Page> history = new ObjectArrayList<>();
    private final ObjectArrayList<Command> commands = new ObjectArrayList<>();
    private final UIElement panel = new UIElement();
    private int anchorX;
    private int anchorY;
    private int width;
    private int height;
    private boolean closeScreenOnEscape;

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
        if (!isDisplayed()) return;
        var ui = getModularUI();
        if (ui != null) ui.shouldCloseOnEsc(closeScreenOnEscape);
        setDisplay(false);
        var root = getParent();
        if (root != null) root.removeChild(this);
        history.clear();
        commands.clear();
        panel.clearAllChildren();
    }

    public void item(Component label, Runnable run) {
        item(label, null, false, run);
    }

    public void item(Component label, @Nullable ResourceLocation block, boolean current, Runnable run) {
        commands.add(new Command(label, block, current, () -> {
            close();
            run.run();
        }));
    }

    public void toggle(Component label, boolean enabled, Runnable run) {
        item(MultiblockWidgets.text("toggle", label, MultiblockWidgets.text(enabled ? "on" : "off")), null, enabled,
                run);
    }

    public void more(Component label, Consumer<PreviewMenu> fill) {
        commands.add(new Command(label.copy().append("  >"), null, false, () -> enter(label, fill)));
    }

    private void enter(Component title, Consumer<PreviewMenu> fill) {
        history.push(new Page(title, fill));
        populate();
    }

    private void back() {
        if (history.size() < 2) close();
        else {
            history.pop();
            populate();
        }
    }

    private void populate() {
        commands.clear();
        history.top().fill().accept(this);
        drawPage(0);
    }

    private void drawPage(int page) {
        panel.clearAllChildren();
        var font = Minecraft.getInstance().font;
        int span = Math.max(104, font.width(history.top().title()) + STEP + 3 * GAP);
        for (var entry : commands) {
            int iconWidth = entry.block() != null ? 2 * STEP : 0;
            span = Math.max(span, font.width(entry.text()) + 4 * GAP + iconWidth);
        }
        span = Math.min(span, width - 2 * GAP);
        int capacity = Math.max(2, (height - 3 * GAP) / STEP - 1);
        boolean paged = commands.size() > capacity;
        if (paged) capacity--;
        int start = page * capacity;
        int end = Math.min(start + capacity, commands.size());
        int size = (end - start + (paged ? 2 : 1)) * STEP + GAP;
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
            if (entry.block() != null) {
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
            int last = (commands.size() - 1) / capacity;
            int half = (inner - GAP) / 2;
            row(GAP, y, half, Component.literal("<"), () -> drawPage(page == 0 ? last : page - 1));
            row(2 * GAP + half, y, inner - GAP - half, Component.literal(">"),
                    () -> drawPage(page == last ? 0 : page + 1));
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
