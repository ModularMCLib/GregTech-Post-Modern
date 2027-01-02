package com.modularmc.gtpm.client.gui;

import com.modularmc.gtpm.api.gui.element.GTSceneElement;
import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUIClientAccess;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Keeps vanilla container input aligned with floating editors on a GT machine screen. */
public final class GTMachineContainerScreen extends ModularUIContainerScreen {

    private final GTMachineUIContainerMenu machineMenu;

    public GTMachineContainerScreen(GTMachineUIContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        machineMenu = menu;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (machineMenu.getModularUI().ui.rootElement instanceof FancyMachineUIWidget shell &&
                    shell.closeLocalEditor())
                return true;
            if (machineMenu.closeDirectionalCover()) return true;
        }
        return super.keyPressed(event);
    }

    private ModularUI refreshPointer(double mouseX, double mouseY) {
        // LDLib routes input and vanilla slot hover through the element cached by the last rendered frame.
        var ui = machineMenu.getModularUI();
        ui.refreshHoveredElementAtScreen((float) mouseX, (float) mouseY);
        return ui;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        refreshPointer(event.x(), event.y());
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (isQuickCrafting) refreshPointer(event.x(), event.y());
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        var ui = refreshPointer(event.x(), event.y());
        int button = event.button();
        if (!isQuickCrafting && ui.getLastMouseDownButton() == button &&
                isPanelOrScenePress(ui.getLastMouseDownElement())) {
            // Vanilla also places or drops a carried stack on release, even when the UI consumed the press.
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) setDragging(false);
            ModularUIClientAccess.getWidget(ui).mouseReleased(event);
            return true;
        }
        return super.mouseReleased(event);
    }

    private static boolean isPanelOrScenePress(@Nullable UIElement target) {
        for (var element = target; element != null; element = element.getParent()) {
            if (element instanceof ItemSlot) return false;
            if (element instanceof ConfiguratorPanel.Tab || element instanceof GTSceneElement) return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        refreshPointer(mouseX, mouseY);
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop) &&
                machineMenu.getModularUI().hitTestAtScreen((float) mouseX, (float) mouseY) == null;
    }

    /** Clears any vanilla click or distribution preview that referred to the editor's previous slots. */
    public void clearCoverSlotInteraction() {
        isQuickCrafting = false;
        quickCraftSlots.clear();
        hoveredSlot = null;
    }
}
