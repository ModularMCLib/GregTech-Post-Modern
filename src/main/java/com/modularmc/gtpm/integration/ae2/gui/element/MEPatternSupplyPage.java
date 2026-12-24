package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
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
                                 source = "Craft",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请求合成")),
                       @Variant(id = "inputs",
                                source = "Inputs",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "所需原料")),
                        @Variant(id = "batch_hint", source = "Number of recipe batches to keep supplied",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "按此份数准备样板原料")),
                        @Variant(id = "gate_0_hint", source = "Always supply the inputs. Click to change the condition.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "持续备料。点击切换条件。")),
                        @Variant(id = "gate_1_hint",
                                 source = "Supply when the primary output is below the threshold. Click to change the condition.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "主产物库存低于阈值时备料。点击切换条件。")),
                        @Variant(id = "gate_2_hint",
                                 source = "Supply while the ME network requests the primary output. Click to change the condition.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "ME 网络请求主产物时备料。点击切换条件。")),
                        @Variant(id = "threshold_hint", source = "Primary output stock threshold in the ME network",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "ME 网络中的主产物库存阈值")),
                        @Variant(id = "request_on", source = "Request missing inputs: enabled",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "缺料时请求合成：已开启")),
                        @Variant(id = "request_off", source = "Request missing inputs: disabled",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "缺料时请求合成：已关闭"))
               })
public final class MEPatternSupplyPage extends UIElement {

    private static final int CONFIG_HEIGHT = 110;

    private final MEPatternConfigInputPartMachine machine;
    private final FancyMachineUIWidget shell;

    public MEPatternSupplyPage(MEPatternConfigInputPartMachine machine, FancyMachineUIWidget shell) {
        this.machine = machine;
        this.shell = shell;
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
                if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !machine.isRemote()) return;
                shell.openLocalSubPage(Component.translatable("gtpm.gui.me_pattern.slot", index + 1),
                        machine.getPageWidth(), CONFIG_HEIGHT, new Group(index));
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            slot.getStyle().tooltips(Component.translatable("gtpm.gui.me_pattern.edit"));
            addChild(UITemplate.setBounds(slot, 8 + i * 18, 28, 18, 18));
        }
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
            craftButton = new GTButtonElement(124, 2, 48, 17, GuiTextures.BUTTON, event -> {
                request = !request;
                apply();
            }).setText(Component.translatable("gtpm.gui.me_supply.craft"));
            addChild(craftButton);
            var batchHint = Component.translatable("gtpm.gui.me_supply.batch_hint");
            var batchLabel = new GTLabelElement(6, 6, 49, 10, "gtpm.gui.me_supply.batch", true);
            batchLabel.getStyle().tooltips(batchHint);
            addChild(batchLabel);
            addChild(new GTIntInputElement(57, 2, 65, 17, () -> copies, value -> {
                copies = value;
                apply();
            }).setMin(1).useMachineInset().setFieldTooltip(batchHint));
            addChild(new GTLabelElement(6, 27, 49, 10, "gtpm.gui.me_supply.gate", true));
            gateButton = new GTButtonElement(57, 23, 56, 17, GuiTextures.BUTTON, event -> {
                gate = (gate + 1) % 3;
                apply();
            });
            limit = new GTIntInputElement(115, 23, 57, 17, () -> threshold, value -> {
                threshold = value;
                apply();
            });
            limit.setMin(1).useMachineInset().setFieldTooltip(Component.translatable("gtpm.gui.me_supply.threshold_hint"));
            addChildren(gateButton, limit);
            addChild(new GTLabelElement(6, 43, 54, 10, "gtpm.gui.me_pattern.items", true));
            addChild(new GTLabelElement(118, 43, 54, 10, "gtpm.gui.me_pattern.fluids", true));
            addChild(new GTLabelElement(62, 43, 54, 10, "gtpm.gui.me_supply.inputs", true));
            var details = PatternDetailsHelper.decodePattern(pattern, machine.getLevel());
            if (details != null) {
                int i = 0;
                for (var input : details.getInputs()) {
                    if (input.getPossibleInputs().length == 0) continue;
                    var stack = input.getPossibleInputs()[0];
                    var element = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                            .setBackgroundTexture(GuiTextures.SLOT);
                    element.addEventListener(UIEvents.TICK, event -> {
                        long total = MathUtils.saturatedMultiplyNonNegative(stack.amount(), input.getMultiplier());
                        total = MathUtils.saturatedMultiplyNonNegative(total, copies);
                        element.setItem(GenericStack.wrapInItemStack(new GenericStack(stack.what(), total)), false);
                    });
                    addChild(UITemplate.setBounds(element, 62 + i % 3 * 18, 54 + i / 3 * 18, 18, 18));
                    if (++i == 9) break;
                }
            }
            var itemHint = MEPatternSlotEditor.label("item_hint");
            var fluidHint = Component.translatable("gtpm.fluid.click_combined");
            for (int i = 0; i < 9; i++) {
                int slot = i;
                var item = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                        .setBackgroundTexture(GuiTextures.SLOT);
                item.getStyle().tooltips(itemHint);
                item.addEventListener(UIEvents.TICK,
                        event -> item.setItem(machine.getCatalysts()[index].getStackInSlot(slot), false));
                var fluid = new GTFluidSlotElement().setAllowClickFilled(false).setAllowClickDrained(false)
                        .setBackgroundTexture(GuiTextures.FLUID_SLOT)
                        .setFluidTank(machine.getTanks()[index].getStorages()[slot], 0);
                fluid.getStyle().tooltips(fluidHint);
                for (UIElement control : ObjectList.<UIElement>of(item, fluid)) {
                    control.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                        if (event.button == 0) machine.rpcToServer("clickSupplyCatalyst", index, slot, control == fluid,
                                event.isShiftDown());
                        event.hasHandler = true;
                        event.stopImmediatePropagation();
                    }, true);
                }
                addChild(UITemplate.setBounds(item, 6 + i % 3 * 18, 54 + i / 3 * 18, 18, 18));
                addChild(UITemplate.setBounds(fluid, 118 + i % 3 * 18, 54 + i / 3 * 18, 18, 18));
            }
            refresh();
        }

        private void apply() {
            refresh();
            machine.rpcToServer("configureSupply", index, pattern, copies, gate, threshold, request);
        }

        private void refresh() {
            gateButton.setText(Component.translatable("gtpm.gui.me_supply.gate_" + gate));
            gateButton.getStyle().tooltips(Component.translatable("gtpm.gui.me_supply.gate_" + gate + "_hint"));
            limit.setVisible(gate == 1);
            limit.setActive(gate == 1);
            craftButton.setButtonIcon(IGuiTexture.EMPTY, request);
            craftButton.getStyle().tooltips(Component.translatable(request ? "gtpm.gui.me_supply.request_on" :
                    "gtpm.gui.me_supply.request_off"));
        }

        @Override
        public void screenTick() {
            if (machine.isRemoved() ||
                    !ItemStack.isSameItemSameComponents(machine.getPatterns().getStackInSlot(index), pattern)) {
                shell.closeLocalSubPage(this);
                return;
            }
            super.screenTick();
        }
    }
}
