package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEWildcardPatternBufferPartMachine;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;

/**
 * Fixed-pixel LDLib2 body for one ME Pattern Buffer menu opening.
 */
@TransVariants(keyPrefix = "gtpm.gui.me_pattern",
               value = {
                       @Variant(id = "scroll", source = "Scroll to view more rows",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "滚动查看其他行")),
                       @Variant(id = "material_hint", source = "Right-click to include or exclude this material",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右键允许或排除此材料"))
               })
public final class MEPatternBufferPageElement extends UIElement {

    public static final int WIDTH = 178;
    private static final int INSET = 8;
    private static final int GRID_TOP = 14;
    private static final int COLUMNS = 9;
    private static final int VISIBLE_ROWS = 6;
    private static final int SLOT_SIZE = 18;
    private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int EDITOR_X = WIDTH - INSET - MEPatternBufferNameEditorElement.WIDTH;

    @Getter
    private final ObjectList<AEPatternViewSlotElement> patternSlots;
    @Getter
    private final GTLabelElement networkStatusLabel;
    @Getter
    private final MEPatternBufferNameEditorElement nameEditor;

    public static int height(int count) {
        return GRID_TOP + SLOT_SIZE * Math.min(VISIBLE_ROWS, Math.ceilDiv(count, COLUMNS)) + 2;
    }

    /**
     * Builds the pattern grid and displays the machine's synchronized network status.
     */
    public MEPatternBufferPageElement(MEPatternBufferPartMachine machine, MEPatternPartMachine entry,
                                      FancyMachineUIWidget shell) {
        var level = shell.getOpeningPlayer().level();
        UITemplate.setBounds(this, 0, 0, WIDTH, machine.getPageHeight());

        int patternSlotCount = machine.getPatternInventory().getSlots();
        var grid = new UIElement();
        int rows = Math.ceilDiv(patternSlotCount, COLUMNS);
        var configureHint = Component.translatable("gtpm.gui.me_pattern.edit");
        ObjectList<AEPatternViewSlotElement> slots = new ObjectArrayList<>(patternSlotCount);
        for (int index = 0; index < patternSlotCount; index++) {
            int patternIndex = index;
            AEPatternViewSlotElement slot = new AEPatternViewSlotElement(
                    machine.getPatternInventory(), patternIndex, level, () -> machine.onPatternChange(patternIndex));
            UITemplate.setBounds(slot, index % COLUMNS * SLOT_SIZE, index / COLUMNS * SLOT_SIZE,
                    SLOT_SIZE, SLOT_SIZE);
            slot.getStyle().tooltips(configureHint);
            slot.setOnAddedTooltips((element, lines) -> {
                String id = machine.recipeId(patternIndex);
                if (!id.isEmpty()) lines.add(Component.literal(id));
            });
            slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !level.isClientSide()) return;
                shell.openLocalSubPage(Component.translatable("gtpm.gui.me_pattern.slot", patternIndex + 1),
                        WIDTH, MEPatternSlotEditor.HEIGHT,
                        new MEPatternSlotEditor(machine, entry, patternIndex, shell));
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            slots.add(slot);
            grid.addChild(slot);
        }
        patternSlots = ObjectLists.unmodifiable(slots);
        if (rows <= VISIBLE_ROWS) {
            addChild(UITemplate.setBounds(grid, INSET, GRID_TOP, GRID_WIDTH, rows * SLOT_SIZE));
        } else {
            grid.getLayout().width(GRID_WIDTH).height(rows * SLOT_SIZE).flexShrink(0);
            addChild(scrollingGrid(grid));
        }
        if (machine instanceof MEWildcardPatternBufferPartMachine wildcard) addMaterials(wildcard);

        nameEditor = new MEPatternBufferNameEditorElement(EDITOR_X, 2, machine);
        networkStatusLabel = new GTLabelElement(INSET, 2, statusWidth(), 10, networkStatus(machine)) {

            private boolean online = machine.isOnline();
            private boolean editing;

            @Override
            public void screenTick() {
                if (editing != nameEditor.isEditing()) {
                    editing = nameEditor.isEditing();
                    getLayout().width(statusWidth());
                }
                if (online != machine.isOnline()) {
                    online = machine.isOnline();
                    setValue(networkStatus(machine));
                    getStyle().tooltips(getValue());
                }
                super.screenTick();
            }
        };
        networkStatusLabel.setId("me_network_status");
        networkStatusLabel.setTextAlignHorizontal(Horizontal.LEFT)
                .setTextWrap(TextWrap.HIDE)
                .setTextAlignVertical(Vertical.CENTER);
        networkStatusLabel.getStyle().overflowVisible(false).tooltips(networkStatus(machine));
        addChildren(networkStatusLabel, nameEditor);
    }

    private static GTScrollerViewElement scrollingGrid(UIElement grid) {
        var view = new GTScrollerViewElement(INSET, GRID_TOP, GRID_WIDTH + SCROLLBAR_WIDTH + 1,
                VISIBLE_ROWS * SLOT_SIZE);
        view.scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .minScrollPixel(SLOT_SIZE).maxScrollPixel(SLOT_SIZE).scrollerViewStyle(0));
        view.verticalContainer(container -> container.getLayout().minHeight(0));
        view.viewPort(port -> {
            port.getLayout().paddingAll(0).minWidth(0).minHeight(0);
            UITemplate.setBackgroundTexture(port, IGuiTexture.EMPTY);
        });
        GTScrollerViewElement.styleCompactVerticalScrollbar(view, MEPatternSlotEditor.label("scroll"));
        view.addScrollViewChild(grid);
        return view;
    }

    private void addMaterials(MEWildcardPatternBufferPartMachine wildcard) {
        int[] scroll = { 0 };
        var materialHint = MEPatternSlotEditor.label("material_hint");
        var scrollHint = MEPatternSlotEditor.label("scroll");
        var count = new GTLabelElement(30, 18, 120, 10);
        count.addEventListener(UIEvents.TICK,
                event -> count.setValue(Component.literal(Integer.toString(wildcard.getMaterials().length))));
        addChild(count);
        for (int i = 0; i < 18; i++) {
            int pos = i;
            var slot = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false);
            slot.setOnAddedTooltips((element, lines) -> {
                lines.add(materialHint);
                if (wildcard.getMaterials().length > 18) lines.add(scrollHint);
            });
            slot.addEventListener(UIEvents.TICK, event -> {
                int index = scroll[0] + pos;
                var list = wildcard.getMaterials();
                var stack = index < list.length ? list[index] : ItemStack.EMPTY;
                slot.setItem(stack, false);
                slot.setBackgroundTexture(!stack.isEmpty() && wildcard.isExcluded(stack) ?
                        GuiTextures.SLOT_DARK : GuiTextures.SLOT);
            });
            slot.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
                int rows = Math.ceilDiv(wildcard.getMaterials().length, 9);
                scroll[0] = Math.clamp(scroll[0] + (event.deltaY > 0 ? -9 : 9), 0, Math.max(0, rows - 2) * 9);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                int index = scroll[0] + pos;
                var list = wildcard.getMaterials();
                if (index < list.length && event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    wildcard.rpcToServer("toggleMaterial", index, list[index]);
                }
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            addChild(UITemplate.setBounds(slot, INSET + pos % 9 * 18, 34 + pos / 9 * 18, 18, 18));
        }
    }

    private int statusWidth() {
        int reserved = nameEditor.isEditing() ? MEPatternBufferNameEditorElement.WIDTH :
                MEPatternBufferNameEditorElement.BUTTON_SIZE;
        return WIDTH - 2 * INSET - reserved - 2;
    }

    private static Component networkStatus(MEPatternBufferPartMachine machine) {
        return Component.translatable(machine.isOnline() ?
                "gtpm.gui.me_network.online" : "gtpm.gui.me_network.offline");
    }
}
