package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * Fixed-pixel LDLib2 body for one ME Pattern Buffer menu opening.
 */
public final class MEPatternBufferPageElement extends UIElement {

    public static final int WIDTH = 178;
    public static final int HEIGHT = 86;

    private static final int INSET = 8;
    private static final int GRID_TOP = 24;
    private static final int SLOT_SIZE = 18;
    private static final int COLUMNS = 9;

    @Getter
    private final List<AEPatternViewSlotElement> patternSlots;
    @Getter
    private final GTLabelElement networkStatusLabel;
    @Getter
    private final MEPatternBufferNameEditorElement nameEditor;

    /**
     * Builds the 9x3 pattern grid and opening-local rename state around synchronized machine data.
     */
    public MEPatternBufferPageElement(MEPatternBufferPartMachine machine, Level level, MachineUIHolder holder) {
        UITemplate.setBounds(this, 0, 0, WIDTH, HEIGHT);
        style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));

        int patternSlotCount = machine.getPatternInventory().getSlots();
        List<AEPatternViewSlotElement> slots = new ArrayList<>(patternSlotCount);
        for (int index = 0; index < patternSlotCount; index++) {
            int patternIndex = index;
            AEPatternViewSlotElement slot = new AEPatternViewSlotElement(
                    machine.getPatternInventory(), patternIndex, level, () -> machine.onPatternChange(patternIndex));
            UITemplate.setBounds(slot, INSET + index % COLUMNS * SLOT_SIZE,
                    GRID_TOP + index / COLUMNS * SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
            slots.add(slot);
            addChild(slot);
        }
        patternSlots = List.copyOf(slots);

        int headerWidth = WIDTH - INSET * 2;
        networkStatusLabel = new GTLabelElement(INSET, INSET,
                headerWidth - MEPatternBufferNameEditorElement.HEIGHT - 4,
                MEPatternBufferNameEditorElement.HEIGHT, networkStatus(machine)) {

            @Override
            public void screenTick() {
                setValue(networkStatus(machine));
                super.screenTick();
            }
        };
        networkStatusLabel.setId("me_network_status");
        networkStatusLabel.setTextAlignHorizontal(Horizontal.LEFT)
                .setTextAlignVertical(Vertical.CENTER)
                .setTextWrap(TextWrap.HOVER_ROLL);
        networkStatusLabel.getStyle().overflowVisible(false);
        addChild(networkStatusLabel);

        nameEditor = new MEPatternBufferNameEditorElement(INSET, INSET, headerWidth, machine,
                editing -> networkStatusLabel.setVisible(!editing));
        addChild(nameEditor);
    }

    private static Component networkStatus(MEPatternBufferPartMachine machine) {
        return Component.translatable(machine.isOnline() ?
                "gtpm.gui.me_network.online" : "gtpm.gui.me_network.offline");
    }
}
