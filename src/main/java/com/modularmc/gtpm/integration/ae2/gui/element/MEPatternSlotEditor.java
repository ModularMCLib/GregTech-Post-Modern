package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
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
                                source = "Item catalysts",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "物品催化剂")),
                       @Variant(id = "fluids",
                                source = "Fluid catalysts",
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
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "解锁"))
               })
public final class MEPatternSlotEditor extends UIElement implements RecipeIdTransferTarget {

    private final MEPatternBufferPartMachine machine;
    private final MEPatternPartMachine entry;
    private final int index;
    private final long revision;
    private final boolean hasPattern;
    private final GTTextFieldElement field;
    private final GTButtonElement lock;
    private final GTButtonElement enabled;
    private String lastId;
    private boolean locked;
    private boolean paused;

    public MEPatternSlotEditor(MEPatternBufferPartMachine machine, MEPatternPartMachine entry, int index, int x,
                               int y) {
        this.machine = machine;
        this.entry = entry;
        this.index = index;
        revision = machine.getPatternRevision(index);
        hasPattern = machine.hasEncodedPattern(index);
        UITemplate.setBounds(this, x, y, 178, 126);
        style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
        addChild(new GTLabelElement(8, 7, 88, 10, Component.translatable("gtpm.gui.me_pattern.slot", index + 1)));
        var close = new GTButtonElement(156, 4, 16, 16, GuiTextures.BUTTON, event -> close());
        addChild(close.setText(Component.literal("×")));
        enabled = new GTButtonElement(99, 4, 54, 16, GuiTextures.BUTTON,
                event -> machine.rpcToServer("setPatternPaused", index, revision, !paused));
        enabled.setActive(hasPattern);
        addChild(enabled);
        var item = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false);
        item.setItem(machine.getPatternInventory().getStackInSlot(index), false);
        addChild(UITemplate.setBounds(item, 8, 25, 18, 18));
        field = new GTTextFieldElement(28, 25, 106, 18).setAnyString();
        field.getLayout().paddingHorizontal(2).paddingVertical(0);
        field.textFieldStyle(style -> style.fontSize(8).placeholder(label("id")));
        field.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !locked) {
                field.setText("", false);
                configure("", false);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }, true);
        field.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER && !locked) {
                configure(field.getText().trim(), true);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }, true);
        lock = new GTButtonElement(136, 25, 34, 18, GuiTextures.BUTTON,
                event -> configure(locked ? lastId : field.getText().trim(), !locked));
        lock.setActive(hasPattern);
        addChildren(field, lock);
        addChild(new GTLabelElement(8, 51, 54, 10, label("items")));
        addChild(new GTLabelElement(116, 51, 54, 10, label("fluids")));
        addChild(new GTLabelElement(70, 67, 46, 10, label("circuit")));
        for (int i = 0; i < 9; i++) {
            int slot = i;
            var ingredient = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                    .setBackgroundTexture(GuiTextures.SLOT);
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
            tank.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button == 0)
                    machine.rpcToServer("clickPatternFluid", index, revision, slot, event.isShiftDown());
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }, true);
            addChild(UITemplate.setBounds(ingredient, 8 + i % 3 * 18, 64 + i / 3 * 18, 18, 18));
            addChild(UITemplate.setBounds(tank, 116 + i % 3 * 18, 64 + i / 3 * 18, 18, 18));
        }
        var circuit = new GTItemSlotElement().setCanPutItems(false).setCanTakeItems(false)
                .setBackgroundTexture(GuiTextures.SLOT);
        circuit.addEventListener(UIEvents.TICK,
                event -> circuit.setItem(machine.getSlotCircuits()[index].getStackInSlot(0), false));
        circuit.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            int value = IntCircuitBehaviour.getCircuitConfiguration(machine.getSlotCircuits()[index].getStackInSlot(0));
            setCircuit(event.button == 1 ? -1 : (value + 1) % 33);
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }, true);
        circuit.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            int value = IntCircuitBehaviour.getCircuitConfiguration(machine.getSlotCircuits()[index].getStackInSlot(0));
            setCircuit(Math.floorMod(value + (event.deltaY > 0 ? 1 : -1), 33));
            event.stopImmediatePropagation();
            event.hasHandler = true;
        });
        addChild(UITemplate.setBounds(circuit, 80, 80, 18, 18));
        refresh();
    }

    private void setCircuit(int value) {
        machine.rpcToServer("configurePatternCircuit", index, revision, value);
    }

    private static Component label(String key) {
        return Component.translatable("gtpm.gui.me_pattern." + key);
    }

    private void close() {
        if (getParent() != null) getParent().removeChild(this);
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
        field.getStyle().tooltips(id.isEmpty() ? label("id") : Component.literal(id));
        lock.setText(label(locked ? "unlock" : "lock"));
        lock.setButtonIcon(IGuiTexture.EMPTY, locked);
        enabled.setText(label(paused ? "enable" : "disable"));
    }

    @Override
    public void screenTick() {
        if (!current()) {
            close();
            return;
        }
        refresh();
        super.screenTick();
    }
}
