package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine;
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import org.lwjgl.glfw.GLFW;

/** Client controls for one revision of a pattern slot, scoped to the opening menu. */
@TransVariants(keyPrefix = "gtpm.gui.me_pattern",
               value = {
                       @Variant(id = "slot",
                                source = "Pattern %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "样板 %s")),
                       @Variant(id = "enable",
                                source = "Enable",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "启用样板")),
                       @Variant(id = "disable",
                                source = "Disable",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "停用样板")),
                       @Variant(id = "items",
                                 source = "Items",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "物品催化剂")),
                       @Variant(id = "fluids",
                                 source = "Fluids",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体催化剂")),
                       @Variant(id = "circuit",
                                source = "Circuit",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "编程电路")),
                       @Variant(id = "edit",
                                source = "Middle click to configure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "中键配置此样板")),
                       @Variant(id = "id",
                                source = "Recipe ID",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方 ID")),
                       @Variant(id = "lock",
                                source = "Lock",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "锁定")),
                       @Variant(id = "unlock",
                                source = "Unlock",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "解锁")),
                        @Variant(id = "requires_pattern",
                                 source = "Insert an encoded pattern to use this control",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "放入已编码样板后可用")),
                        @Variant(id = "id_hint",
                                 source = "Enter or transfer a recipe ID from JEI/EMI. Right-click to clear.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "输入配方 ID，或从 JEI／EMI 转移。右键清空。")),
                        @Variant(id = "lock_hint",
                                 source = "Lock the recipe ID. You can also press Enter in the field.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "锁定配方 ID，也可以在输入框内按回车。")),
                        @Variant(id = "unlock_hint",
                                 source = "Unlock the recipe ID for editing",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "解锁后可以修改配方 ID")),
                        @Variant(id = "item_hint",
                                 source = "Item catalyst: click with an item to insert, or with an empty cursor to take it out.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "物品催化剂：手持物品点击放入，空手点击取出。")),
                        @Variant(id = "circuit_hint",
                                 source = "Left-click or scroll to change the circuit, right-click to clear it.",
                                 translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                             text = "左键或滚轮调整电路，右键清除。"))
               })
public final class MEPatternSlotEditor extends UIElement implements RecipeIdTransferTarget {

    static final int HEIGHT = 104;

    private final MEPatternBufferPartMachine machine;
    private final MEPatternPartMachine entry;
    private final FancyMachineUIWidget shell;
    private final int index;
    private final long revision;
    private final boolean hasPattern;
    private final GTTextFieldElement field;
    private final GTButtonElement lock;
    private final GTButtonElement enabled;
    private String lastId;
    private boolean locked;
    private boolean paused;

    MEPatternSlotEditor(MEPatternBufferPartMachine machine, MEPatternPartMachine entry, int index,
                        FancyMachineUIWidget shell) {
        this.machine = machine;
        this.entry = entry;
        this.index = index;
        this.shell = shell;
        revision = machine.getPatternRevision(index);
        hasPattern = machine.hasEncodedPattern(index);
        enabled = new GTButtonElement(63, 29, 52, 16, GuiTextures.BUTTON,
                event -> machine.rpcToServer("setPatternPaused", index, revision, !paused));
        enabled.setActive(hasPattern);
        addChild(enabled);
        var item = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                .setBackgroundTexture(GuiTextures.SLOT);
        item.setItem(machine.getPatternInventory().getStackInSlot(index), false);
        if (!hasPattern) item.getStyle().tooltips(label("requires_pattern"));
        addChild(UITemplate.setBounds(item, 8, 4, 18, 18));
        field = new GTTextFieldElement(28, 4, 104, 18).setAnyString().useMachineInset();
        field.getLayout().paddingHorizontal(3).paddingTop(4).paddingBottom(0);
        field.textFieldStyle(style -> style.fontSize(8)
                .placeholder(label("id").copy().withColor(MachineUIStyles.palette().textColor())));
        field.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !locked) {
                field.setText("", false);
                configure("", false);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }, true);
        field.addEventListener(UIEvents.KEY_DOWN, event -> {
            if ((event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) && !locked) {
                configure(field.getText().trim(), true);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }, true);
        lock = new GTButtonElement(134, 4, 36, 18, GuiTextures.BUTTON,
                event -> configure(locked ? lastId : field.getText().trim(), !locked));
        lock.setActive(hasPattern);
        addChildren(field, lock);
        addChild(new GTLabelElement(8, 33, 54, 10, label("items")));
        addChild(new GTLabelElement(116, 33, 54, 10, label("fluids")));
        addChild(new GTLabelElement(68, 52, 46, 10, label("circuit")));
        var itemHint = label("item_hint");
        var fluidHint = Component.translatable("gtpm.fluid.click_combined");
        for (int i = 0; i < 9; i++) {
            int slot = i;
            var ingredient = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                    .setBackgroundTexture(GuiTextures.SLOT);
            ingredient.getStyle().tooltips(itemHint);
            ingredient.addEventListener(UIEvents.TICK,
                    event -> ingredient.setItem(machine.getSlotItems()[index].getStackInSlot(slot), false));
            ingredient.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button == 0) machine.rpcToServer("clickPatternItem", index, revision, slot);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            var tank = new GTFluidSlotElement().setAllowClickFilled(false).setAllowClickDrained(false)
                    .setBackgroundTexture(GuiTextures.FLUID_SLOT)
                    .setFluidTank(machine.getSlotFluids()[index].getStorages()[slot], 0);
            tank.getStyle().tooltips(fluidHint);
            tank.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button == 0)
                    machine.rpcToServer("clickPatternFluid", index, revision, slot, event.isShiftDown());
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            addChild(UITemplate.setBounds(ingredient, 8 + i % 3 * 18, 45 + i / 3 * 18, 18, 18));
            addChild(UITemplate.setBounds(tank, 116 + i % 3 * 18, 45 + i / 3 * 18, 18, 18));
        }
        var circuit = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                .setBackgroundTexture(GuiTextures.SLOT);
        circuit.getStyle().tooltips(label("circuit_hint"));
        circuit.addEventListener(UIEvents.TICK,
                event -> circuit.setItem(machine.getSlotCircuits()[index].getStackInSlot(0), false));
        circuit.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                setCircuit(-1);
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                int value = IntCircuitBehaviour
                        .getCircuitConfiguration(machine.getSlotCircuits()[index].getStackInSlot(0));
                setCircuit((value + 1) % 33);
            }
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }, true);
        circuit.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            int value = IntCircuitBehaviour.getCircuitConfiguration(machine.getSlotCircuits()[index].getStackInSlot(0));
            setCircuit(Math.floorMod(value + (event.deltaY > 0 ? 1 : -1), 33));
            event.stopImmediatePropagation();
            event.hasHandler = true;
        });
        addChild(UITemplate.setBounds(circuit, 80, 63, 18, 18));
        refresh();
    }

    private void setCircuit(int value) {
        machine.rpcToServer("configurePatternCircuit", index, revision, value);
    }

    static Component label(String key) {
        return Component.translatable("gtpm.gui.me_pattern." + key);
    }

    @Override
    public boolean acceptsTransfer() {
        return hasPattern && !locked && current() && isActiveInHierarchy();
    }

    private boolean current() {
        return !machine.isRemoved() && machine.getPatternRevision(index) == revision &&
                machine.hasEncodedPattern(index) == hasPattern;
    }

    @Override
    public boolean transfer(ResourceLocation id) {
        if (!acceptsTransfer()) return false;
        field.setText(id.toString(), false);
        configure(id.toString(), true);
        return true;
    }

    private void configure(String id, boolean lockRecipe) {
        if (!hasPattern || !current() || id.length() > 256 || !id.isEmpty() && ResourceLocation.tryParse(id) == null)
            return;
        machine.rpcToServer("configurePatternRecipe", index, revision, id, lockRecipe);
    }

    private void refresh() {
        String id = machine.recipeId(index);
        boolean isLocked = machine.lockedRecipe(index, entry) != null;
        boolean isPaused = machine.isSlotPaused(index);
        if (id.equals(lastId) && locked == isLocked && paused == isPaused) return;
        if (!id.equals(lastId) || locked != isLocked) field.setText(id, false);
        lastId = id;
        locked = isLocked;
        paused = isPaused;
        field.setActive(hasPattern && !locked);
        Component fieldHint = label(!hasPattern ? "requires_pattern" : locked ? "unlock_hint" : "id_hint");
        if (id.isEmpty()) field.getStyle().tooltips(fieldHint);
        else field.getStyle().tooltips(Component.literal(id), fieldHint);
        lock.setText(label(locked ? "unlock" : "lock"));
        lock.getStyle().tooltips(label(!hasPattern ? "requires_pattern" : locked ? "unlock_hint" : "lock_hint"));
        lock.setButtonIcon(IGuiTexture.EMPTY, locked);
        var toggle = label(paused ? "enable" : "disable");
        enabled.setText(toggle);
        enabled.getStyle().tooltips(hasPattern ? toggle : label("requires_pattern"));
    }

    @Override
    public void screenTick() {
        if (!current()) {
            shell.closeLocalSubPage(this);
            return;
        }
        refresh();
        super.screenTick();
    }
}
