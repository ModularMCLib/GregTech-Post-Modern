package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.feature.multiblock.PumpHatch;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.utils.GTUtil;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public class PumpHatchPartMachine extends FluidHatchPartMachine
                                  implements PumpHatch {

    public PumpHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, IO.OUT, FluidType.BUCKET_VOLUME, 1);
    }

    @Override
    protected NotifiableFluidTank createTank(long initialCapacity, int slots) {
        return super.createTank(initialCapacity, slots)
                .setFilter(f -> f.is(GTMaterials.Water.getFluidTag()));
    }

    @Override
    public UI createUI(Player player, MachineUIHolder holder) {
        UIElement root = new UIElement();
        UITemplate.setBounds(root, 0, 0, 176, 166);
        UITemplate.setBackgroundTexture(root, GuiTextures.BACKGROUND);
        root.addChild(new GTImageElement(7, 16, 81, 55, GuiTextures.DISPLAY));
        root.addChild(createFluidAmountLabel());
        root.addChild(createFluidAmountValueLabel());
        root.addChild(createTitleLabel());
        root.addChild(createFluidSlot(player, holder));
        root.addChild(createWorkingEnabledToggle());
        root.addChild(UITemplate.bindPlayerInventory(player.getInventory(), GuiTextures.SLOT, 7, 84, true));
        return UI.of(root);
    }

    GTToggleButtonElement createWorkingEnabledToggle() {
        return new GTToggleButtonElement(7, 53, 18, 18,
                GuiTextures.BUTTON_FLUID_OUTPUT, this::isWorkingEnabled, this::setWorkingEnabled)
                .setShouldUseBaseBackground()
                .setTooltipText("gtpm.gui.fluid_auto_input.tooltip");
    }

    private GTLabelElement createTitleLabel() {
        GTLabelElement label = new GTLabelElement(6, 6, 164, 10,
                getBlockState().getBlock().getDescriptionId(), true);
        label.textStyle(style -> style
                .textColor(0x404040)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private static GTLabelElement createFluidAmountLabel() {
        GTLabelElement label = new GTLabelElement(11, 20, 73, 10, "gtpm.gui.fluid_amount", true);
        label.textStyle(style -> style
                .textColor(GTLabelElement.DISPLAY_TEXT_COLOR)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private GTLabelElement createFluidAmountValueLabel() {
        GTLabelElement label = new GTLabelElement(11, 30, 73, 10) {

            @Override
            public void screenTick() {
                setValue(Component.literal(getFluidAmountText()));
                super.screenTick();
            }
        };
        label.setValue(Component.literal(getFluidAmountText()));
        label.textStyle(style -> style
                .textColor(-1)
                .textShadow(true)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private String getFluidAmountText() {
        return String.valueOf(FluidUtil.getStack(tank, 0).getAmount());
    }

    private GTFluidSlotElement createFluidSlot(Player player, MachineUIHolder holder) {
        GTFluidSlotElement fluidSlot = new GTFluidSlotElement()
                .setFluidTank(tank.getStorages()[0], 0)
                .setShowAmount(true)
                .setAllowClickFilled(true)
                .setAllowClickDrained(io.support(IO.IN))
                .setBackgroundTexture(GuiTextures.FLUID_SLOT);
        fluidSlot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == 0 && player.level().isClientSide() &&
                    FluidContainerSlotInteraction.hasFluidContainer(player.containerMenu.getCarried())) {
                boolean shiftDown = GTUtil.isShiftDown();
                holder.getMachine().rpcToServer("clickPumpHatchFluidSlot", shiftDown);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return UITemplate.setBounds(fluidSlot, 90, 35, 18, 18);
    }

    @RPCMethod
    public void clickPumpHatchFluidSlot(RPCSender sender, boolean shiftDown) {
        var player = sender.asPlayer();
        if (player == null) return;
        new FluidContainerSlotInteraction(tank.getStorages()[0], true, io.support(IO.IN)).click(player, shiftDown);
    }

    // By returning false here, we don't allow shift-clicking
    // with a screwdriver to swap the IO.
    @Override
    public boolean swapIO() {
        return false;
    }
}
