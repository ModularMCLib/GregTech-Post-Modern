package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEWildcardPatternBufferPartMachine;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;

/**
 * Fixed-pixel LDLib2 body for one ME Pattern Buffer menu opening.
 */
public final class MEPatternBufferPageElement extends UIElement {

    public static final int WIDTH = 178;
    private static final int PER_PAGE = 54;
    private int page;
    private MEPatternSlotEditor editor;

    public static int height(int count) {
        return 16 + 18 * Math.ceilDiv(Math.min(PER_PAGE, count), 9);
    }

    private static final int INSET = 8;
    private static final int GRID_TOP = 14;
    private static final int EDITOR_X = WIDTH - INSET - MEPatternBufferNameEditorElement.WIDTH;

    @Getter
    private final ObjectList<AEPatternViewSlotElement> patternSlots;
    @Getter
    private final GTLabelElement networkStatusLabel;
    @Getter
    private final MEPatternBufferNameEditorElement nameEditor;

    /**
     * Builds the 9x3 pattern grid and displays the machine's synchronized network status.
     */
    public MEPatternBufferPageElement(MEPatternBufferPartMachine machine, Level level, MachineUIHolder holder) {
        this(machine, level, holder, machine);
    }

    public MEPatternBufferPageElement(MEPatternBufferPartMachine machine, Level level, MachineUIHolder holder,
                                      MEPatternPartMachine entry) {
        UITemplate.setBounds(this, 0, 0, WIDTH, machine.getPageHeight());
        style(style -> style.overflowVisible(true));

        int patternSlotCount = machine.getPatternInventory().getSlots();
        ObjectList<AEPatternViewSlotElement> slots = new ObjectArrayList<>(patternSlotCount);
        for (int index = 0; index < patternSlotCount; index++) {
            int patternIndex = index;
            AEPatternViewSlotElement slot = new AEPatternViewSlotElement(
                    machine.getPatternInventory(), patternIndex, level, () -> machine.onPatternChange(patternIndex));
            int local = index % PER_PAGE;
            UITemplate.setBounds(slot, INSET + local % 9 * 18, GRID_TOP + local / 9 * 18, 18, 18);
            slot.setOnAddedTooltips((element, lines) -> {
                if (!machine.getPatternInventory().getStackInSlot(patternIndex).isEmpty()) {
                    lines.add(Component.translatable("gtpm.gui.me_pattern.edit"));
                    String id = machine.recipeId(patternIndex);
                    if (!id.isEmpty()) lines.add(Component.literal(id));
                }
            });
            slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !level.isClientSide() ||
                        machine.getPatternInventory().getStackInSlot(patternIndex).isEmpty())
                    return;
                if (editor != null) removeChild(editor);
                int x = getPositionX() + WIDTH + 184 <= getModularUI().getScreenWidth() ? WIDTH + 6 : 0;
                int y = x == 0 ? Math.max(-(int) getPositionY() + 2, height(patternSlotCount) - 126) : 0;
                editor = new MEPatternSlotEditor(machine, entry, patternIndex, x, y);
                addChild(editor);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            slot.setVisible(index < PER_PAGE);
            slot.setActive(index < PER_PAGE);
            slots.add(slot);
            addChild(slot);
        }
        patternSlots = ObjectLists.unmodifiable(slots);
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
        if (patternSlotCount > PER_PAGE) {
            for (int direction : new int[] { -1, 1 }) {
                var button = new GTButtonElement(direction < 0 ? 122 : 140, 0, 16, 13, GuiTextures.BUTTON,
                        event -> changePage(direction)).setText(Component.literal(direction < 0 ? "<" : ">"));
                button.addEventListener(UIEvents.TICK, event -> button.setVisible(!nameEditor.isEditing()));
                addChild(button);
            }
        }
    }

    private void addMaterials(MEWildcardPatternBufferPartMachine wildcard) {
        int[] scroll = { 0 };
        var count = new GTLabelElement(30, 18, 120, 10);
        count.addEventListener(UIEvents.TICK,
                event -> count.setValue(Component.literal(Integer.toString(wildcard.getMaterials().length))));
        addChild(count);
        for (int i = 0; i < 18; i++) {
            int pos = i;
            var slot = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false);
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

    private void changePage(int step) {
        if (editor != null) removeChild(editor);
        page = Math.floorMod(page + step, Math.ceilDiv(patternSlots.size(), PER_PAGE));
        for (int i = 0; i < patternSlots.size(); i++) {
            boolean visible = i / PER_PAGE == page;
            patternSlots.get(i).setVisible(visible);
            patternSlots.get(i).setActive(visible);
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
