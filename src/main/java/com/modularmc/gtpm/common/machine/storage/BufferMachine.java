package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IFancyUIMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.common.machine.trait.AutoOutputTrait;
import com.modularmc.gtpm.utils.GTUtil;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import lombok.Getter;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class BufferMachine extends MetaMachine implements ITieredMachine, IFancyUIMachine {

    public static final int TANK_SIZE = 64000;

    @SaveField
    @Getter
    protected final NotifiableItemStackHandler inventory;

    @SaveField
    @Getter
    protected final NotifiableFluidTank tank;
    @SaveField
    @SyncToClient
    public final AutoOutputTrait autoOutput;

    public BufferMachine(BlockEntityCreationInfo info) {
        super(info);
        int tier = getTier();
        this.inventory = attachTrait(new NotifiableItemStackHandler(getInventorySize(tier), IO.BOTH));
        this.tank = attachTrait(new NotifiableFluidTank(getTankSize(tier), TANK_SIZE, IO.BOTH));
        this.autoOutput = attachTrait(new AutoOutputTrait(List.of(inventory), List.of(tank)));
    }

    ////////////////////////////////
    // ***** Initialization ******//
    ////////////////////////////////

    public static int getInventorySize(int tier) {
        return (int) Math.pow(tier + 2, 2);
    }

    public static int getTankSize(int tier) {
        return tier + 2;
    }

    ////////////////////////////////
    // ********** GUI *********** //
    ////////////////////////////////

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        int invTier = getTankSize(getTier());
        UIElement root = UITemplate.setBounds(new UIElement(), 0, 0,
                getPageWidth(), getPageHeight());
        UIElement container = UITemplate.setBounds(new UIElement(), 4, 4,
                18 * (invTier + 1) + 8, 18 * invTier + 8);
        container.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));

        int index = 0;
        for (int y = 0; y < invTier; y++) {
            for (int x = 0; x < invTier; x++) {
                container.addChild(createItemSlot(index++, 4 + x * 18, 4 + y * 18));
            }
        }

        index = 0;
        for (int y = 0; y < invTier; y++) {
            container.addChild(createFluidSlot(shell, index++, 4 + invTier * 18, 4 + y * 18));
        }

        root.addChild(container);
        return root;
    }

    @Override
    public int getPageWidth() {
        return 18 * (getTankSize(getTier()) + 1) + 16;
    }

    @Override
    public int getPageHeight() {
        return 18 * getTankSize(getTier()) + 16;
    }

    private GTItemSlotElement createItemSlot(int slot, int x, int y) {
        GTItemSlotElement slotElement = new GTItemSlotElement(getInventory().storage, slot)
                .setCanPutItems(true)
                .setCanTakeItems(true)
                .setBackgroundTexture(GuiTextures.SLOT);
        return UITemplate.setBounds(slotElement, x, y, 18, 18);
    }

    private GTFluidSlotElement createFluidSlot(FancyMachineUIWidget shell, int tankIndex, int x, int y) {
        GTFluidSlotElement fluidSlot = new GTFluidSlotElement()
                .setFluidTank(tank.getStorages()[tankIndex], 0)
                .setShowAmount(true)
                .setAllowClickFilled(true)
                .setAllowClickDrained(true)
                .setBackgroundTexture(GuiTextures.FLUID_SLOT);
        var openingPlayer = shell.getOpeningPlayer();
        fluidSlot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && openingPlayer.level().isClientSide() &&
                    FluidContainerSlotInteraction.hasFluidContainer(openingPlayer.containerMenu.getCarried())) {
                boolean shiftDown = GTUtil.isShiftDown();
                shell.getHolder().getMachine().rpcToServer("clickBufferFluidSlot", tankIndex, shiftDown);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return UITemplate.setBounds(fluidSlot, x, y, 18, 18);
    }

    @RPCMethod
    public void clickBufferFluidSlot(RPCSender sender, int tankIndex, boolean shiftDown) {
        var player = sender.asPlayer();
        if (player == null || tankIndex < 0 || tankIndex >= tank.getStorages().length) return;
        new FluidContainerSlotInteraction(tank.getStorages()[tankIndex], true, true).click(player, shiftDown);
    }
}
