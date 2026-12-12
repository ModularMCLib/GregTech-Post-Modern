package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action;

/** A context menu confined to one preview, including nested pages in small JEI and EMI layouts. */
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

    private record Command(Component text, Runnable run) {}

    private static final int SPACING = ROW + 1;
    private final ObjectArrayList<Page> history = new ObjectArrayList<>();
    private final ObjectArrayList<Command> commands = new ObjectArrayList<>();
    private final UIElement panel = new UIElement();
    private int anchorX;
    private int anchorY;
    private int width;
    private int height;

    public PreviewMenu() {
        setDisplay(false);
        getStyle().zIndex(50);
        panel.getStyle().backgroundTexture(GuiTextures.colorRect(0xf51a222a));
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

    public void open(int x, int y, int width, int height, Component title, Consumer<PreviewMenu> fill) {
        anchorX = x;
        anchorY = y;
        this.width = width;
        this.height = height;
        UITemplate.setBounds(this, 0, 0, width, height);
        history.clear();
        setDisplay(true);
        enter(title, fill);
        focus();
    }

    public void close() {
        if (!isDisplayed()) return;
        setDisplay(false);
        history.clear();
        commands.clear();
        panel.clearAllChildren();
    }

    public void item(Component label, Runnable run) {
        commands.add(new Command(label, () -> {
            close();
            run.run();
        }));
    }

    public void more(Component label, Consumer<PreviewMenu> fill) {
        commands.add(new Command(label.copy().append("  >"), () -> enter(label, fill)));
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
        int span = Math.max(96, font.width(history.top().title()) + 28);
        for (var entry : commands) span = Math.max(span, font.width(entry.text()) + 16);
        span = Math.min(span, width - 2 * GAP);
        int capacity = Math.max(2, (height - 3 * GAP) / SPACING - 1);
        boolean paged = commands.size() > capacity;
        if (paged) capacity--;
        int start = page * capacity;
        int end = Math.min(start + capacity, commands.size());
        int size = (end - start + (paged ? 2 : 1)) * SPACING + GAP - 1;
        UITemplate.setBounds(panel, place(anchorX, span, width), place(anchorY, size, height), span, size);
        var title = Component.literal(history.size() > 1 ? "<  " : "").append(history.top().title());
        row(2, 2, span - GAP, title, this::back, true);
        int y = 2 + SPACING;
        for (int i = start; i < end; i++, y += SPACING) {
            var entry = commands.get(i);
            row(2, y, span - GAP, entry.text(), entry.run(), false);
        }
        if (paged) {
            int last = (commands.size() - 1) / capacity;
            int half = (span - GAP - 1) / 2;
            row(2, y, half, Component.literal("<"), () -> drawPage(page == 0 ? last : page - 1), false);
            row(3 + half, y, span - 5 - half, Component.literal(">"), () -> drawPage(page == last ? 0 : page + 1),
                    false);
        }
    }

    private static int place(int cursor, int size, int extent) {
        int start = cursor + size + GAP <= extent ? cursor : cursor - size;
        return Math.clamp(start, GAP, Math.max(GAP, extent - size - GAP));
    }

    private void row(int x, int y, int span, Component label, Runnable command, boolean header) {
        var button = action(x, y, span, Component.literal("  ").append(label), command);
        button.setButtonTextures(GuiTextures.colorRect(header ? 0xff235968 : 0xff303c47),
                GuiTextures.colorRect(0xff396e83), GuiTextures.colorRect(0xff245161));
        button.textStyle(style -> style.textAlignHorizontal(Horizontal.LEFT)
                .textColor(header ? 0xffa6f3fc : 0xffffffff));
        if (Minecraft.getInstance().font.width(label) + 10 <= span) button.getStyle().tooltips(new String[0]);
        panel.addChild(button);
    }
}
