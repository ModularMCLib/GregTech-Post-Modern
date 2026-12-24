package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternConfigInputPartMachine;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.lwjgl.glfw.GLFW;

@TransVariants(keyPrefix = "gtpm.gui.me_supply",
               value = {
                       @Variant(id = "batch",
                                source = "Batches",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "备料份数")),
                       @Variant(id = "gate",
                                source = "Condition",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "备料条件")),
                       @Variant(id = "gate_0",
                                source = "Always",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "持续备料")),
                       @Variant(id = "gate_1",
                                source = "Below",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "低于目标")),
                       @Variant(id = "gate_2",
                                source = "On request",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "按请求")),
                       @Variant(id = "craft",
                                source = "Request missing inputs",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "缺料时请求合成")),
                       @Variant(id = "inputs",
                                source = "Inputs",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "所需原料"))
               })
public final class MEPatternSupplyPage extends UIElement {

    private final MEPatternConfigInputPartMachine machine;
    private UIElement editor;

    public MEPatternSupplyPage(MEPatternConfigInputPartMachine machine) {
        this.machine = machine;
        UITemplate.setBounds(this, 0, 0, 178, 70);
        style(style -> style.overflowVisible(true));
        addChild(new GTLabelElement(8, 14, 150, 10) {

            @Override
            public void screenTick() {
                setValue(Component.translatable(
                        machine.isOnline() ? "gtpm.gui.me_network.online" : "gtpm.gui.me_network.offline"));
                super.screenTick();
            }
        });
        for (int i = 0; i < MEPatternConfigInputPartMachine.GROUPS; i++) {
            int index = i;
            var slot = new AEPatternViewSlotElement(machine.getPatterns(), i, machine.getLevel(),
                    machine::patternChanged);
            slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !machine.isRemote() ||
                        machine.getPatterns().getStackInSlot(index).isEmpty())
                    return;
                closeEditor();
                editor = new Group(index);
                addChild(editor);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            slot.setOnAddedTooltips((s, lines) -> lines.add(Component.translatable("gtpm.gui.me_pattern.edit")));
            addChild(UITemplate.setBounds(slot, 8 + i * 18, 28, 18, 18));
        }
    }

    private void closeEditor() {
        if (editor != null) removeChild(editor);
        editor = null;
    }

    private final class Group extends UIElement {

        private final int index;
        private final ItemStack pattern;
        private int copies;
        private int gate;
        private int threshold;
        private boolean request;
        private final GTButtonElement craftButton;
        private final GTButtonElement gateButton;
        private final GTIntInputElement limit;

        private Group(int index) {
            this.index = index;
            pattern = machine.getPatterns().getStackInSlot(index).copy();
            copies = machine.getBatches()[index];
            gate = machine.getGates()[index];
            threshold = machine.getThresholds()[index];
            request = machine.requestsCrafting(index);
            int x = MEPatternSupplyPage.this.getPositionX() + 364 <=
                    MEPatternSupplyPage.this.getModularUI().getScreenWidth() ? 184 : 0;
            UITemplate.setBounds(this, x, x == 0 ? -34 : 0, 178, 153);
            style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
            addChild(new GTLabelElement(8, 7, 72, 10, Component.translatable("gtpm.gui.me_pattern.slot", index + 1)));
            addChild(new GTButtonElement(155, 4, 16, 16, GuiTextures.BUTTON, event -> closeEditor())
                    .setText(Component.literal("×")));
            craftButton = new GTButtonElement(78, 4, 75, 16, GuiTextures.BUTTON, event -> {
                request = !request;
                apply();
            }).setText(Component.translatable("gtpm.gui.me_supply.craft"));
            addChild(craftButton);
            addChild(new GTLabelElement(8, 29, 54, 10, "gtpm.gui.me_supply.batch", true));
            addChild(new GTIntInputElement(66, 25, 104, 17, () -> copies, value -> {
                copies = value;
                apply();
            }).setMin(1).setMax(Integer.MAX_VALUE));
            addChild(new GTLabelElement(8, 50, 54, 10, "gtpm.gui.me_supply.gate", true));
            gateButton = new GTButtonElement(66, 46, 54, 17, GuiTextures.BUTTON, event -> {
                gate = (gate + 1) % 3;
                apply();
            });
            limit = new GTIntInputElement(122, 46, 48, 17, () -> threshold, value -> {
                threshold = value;
                apply();
            });
            limit.setMin(1).setMax(Integer.MAX_VALUE);
            addChildren(gateButton, limit);
            addChild(new GTLabelElement(8, 73, 54, 10, "gtpm.gui.me_pattern.items", true));
            addChild(new GTLabelElement(116, 73, 54, 10, "gtpm.gui.me_pattern.fluids", true));
            addChild(new GTLabelElement(68, 73, 48, 10, "gtpm.gui.me_supply.inputs", true));
            var details = PatternDetailsHelper.decodePattern(pattern, machine.getLevel());
            if (details != null) {
                int i = 0;
                for (var input : details.getInputs()) {
                    if (input.getPossibleInputs().length == 0) continue;
                    var stack = input.getPossibleInputs()[0];
                    var element = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false);
                    element.addEventListener(UIEvents.TICK, event -> {
                        long total = MathUtils.saturatedMultiplyNonNegative(stack.amount(), input.getMultiplier());
                        total = MathUtils.saturatedMultiplyNonNegative(total, copies);
                        element.setItem(GenericStack.wrapInItemStack(new GenericStack(stack.what(), total)), false);
                    });
                    addChild(UITemplate.setBounds(element, 63 + i % 3 * 18, 86 + i / 3 * 18, 18, 18));
                    if (++i == 9) break;
                }
            }
            for (int i = 0; i < 9; i++) {
                int slot = i;
                var item = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                        .setBackgroundTexture(GuiTextures.SLOT);
                item.addEventListener(UIEvents.TICK,
                        event -> item.setItem(machine.getCatalysts()[index].getStackInSlot(slot), false));
                var fluid = new GTFluidSlotElement().setAllowClickFilled(false).setAllowClickDrained(false)
                        .setBackgroundTexture(GuiTextures.FLUID_SLOT)
                        .setFluidTank(machine.getTanks()[index].getStorages()[slot], 0);
                for (UIElement control : ObjectList.<UIElement>of(item, fluid)) {
                    control.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                        if (event.button == 0) machine.rpcToServer("clickSupplyCatalyst", index, slot, control == fluid,
                                event.isShiftDown());
                        event.hasHandler = true;
                        event.stopImmediatePropagation();
                    }, true);
                }
                addChild(UITemplate.setBounds(item, 8 + i % 3 * 18, 86 + i / 3 * 18, 18, 18));
                addChild(UITemplate.setBounds(fluid, 116 + i % 3 * 18, 86 + i / 3 * 18, 18, 18));
            }
            refresh();
        }

        private void apply() {
            refresh();
            machine.rpcToServer("configureSupply", index, pattern, copies, gate, threshold, request);
        }

        private void refresh() {
            gateButton.setText(Component.translatable("gtpm.gui.me_supply.gate_" + gate));
            limit.setVisible(gate == 1);
            limit.setActive(gate == 1);
            craftButton.setButtonIcon(IGuiTexture.EMPTY, request);
        }

        @Override
        public void screenTick() {
            if (!ItemStack.isSameItemSameComponents(machine.getPatterns().getStackInSlot(index), pattern)) {
                closeEditor();
                return;
            }
            super.screenTick();
        }
    }
}
