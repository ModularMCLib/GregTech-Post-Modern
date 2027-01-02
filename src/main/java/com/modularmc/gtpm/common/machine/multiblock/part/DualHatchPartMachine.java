package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.DistinctPartConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.integration.xei.GTXEIHelper;
import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.gtpm.utils.ISubscription;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public class DualHatchPartMachine extends ItemBusPartMachine {

    public static final int INITIAL_TANK_CAPACITY = 16 * FluidType.BUCKET_VOLUME;

    @SaveField
    public final NotifiableFluidTank tank;

    @Nullable
    protected ISubscription tankSubs;

    private boolean hasFluidHandler;
    private boolean hasItemHandler;

    public DualHatchPartMachine(BlockEntityCreationInfo info, IO io) {
        super(info, io);
        this.tank = attachTrait(new NotifiableFluidTank(tankSlotsForInventory(getInventorySize()),
                getTankCapacity(INITIAL_TANK_CAPACITY, getTier()), io));
    }

    ////////////////////////////////
    // ***** Initialization ******//
    ////////////////////////////////

    public static long getTankCapacity(long initialCapacity, int tier) {
        return initialCapacity * (1L << (tier - 6));
    }

    @Override
    public int getInventorySize() {
        return itemSlots(getTier());
    }

    public static int itemSlots(int tier) {
        int side = tier - 4;
        return side * side;
    }

    public static int tankSlotsForInventory(int itemSlots) {
        return (int) Math.sqrt(itemSlots);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        tankSubs = tank.addChangedListener(this::updateInventorySubscription);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (tankSubs != null) {
            tankSubs.unsubscribe();
            tankSubs = null;
        }
    }

    ///////////////////////////////
    // ******** Auto IO *********//
    ///////////////////////////////

    @Override
    protected void updateInventorySubscription() {
        boolean canOutput = io == IO.OUT && (!tank.isEmpty() || !getInventory().isEmpty());
        var level = getLevel();
        if (level != null) {
            this.hasItemHandler = GTTransferUtils.hasAdjacentItemHandler(level, getBlockPos(), getFrontFacing());
            this.hasFluidHandler = GTTransferUtils.hasAdjacentFluidHandler(level, getBlockPos(), getFrontFacing());
        } else {
            this.hasItemHandler = false;
            this.hasFluidHandler = false;
        }

        if (isWorkingEnabled() && (canOutput || io.support(IO.IN)) && (hasItemHandler || hasFluidHandler)) {
            autoIOSubs = subscribeServerTick(autoIOSubs, this::autoIO);
        } else if (autoIOSubs != null) {
            autoIOSubs.unsubscribe();
            autoIOSubs = null;
        }
    }

    @Override
    protected void autoIO() {
        if (getOffsetTimer() % 5 == 0) {
            if (isWorkingEnabled()) {
                if (io.support(IO.OUT)) {
                    if (hasItemHandler) {
                        getInventory().exportToNearby(getFrontFacing());
                    }
                    if (hasFluidHandler) {
                        tank.exportToNearby(getFrontFacing());
                    }
                }
                if (io.support(IO.IN)) {
                    if (hasItemHandler) {
                        getInventory().importFromNearby(getFrontFacing());
                    }
                    if (hasFluidHandler) {
                        tank.importFromNearby(getFrontFacing());
                    }
                }
            }
            updateInventorySubscription();
        }
    }

    @Override
    public boolean swapIO() {
        BlockPos blockPos = getBlockPos();
        MachineDefinition newDefinition = null;

        if (io == IO.IN) {
            newDefinition = GTMachines.DUAL_EXPORT_HATCH[this.getTier()];
        } else if (io == IO.OUT) {
            newDefinition = GTMachines.DUAL_IMPORT_HATCH[this.getTier()];
        }
        if (newDefinition == null) return false;

        BlockState newBlockState = newDefinition.getBlock().defaultBlockState();

        getLevel().setBlockAndUpdate(blockPos, newBlockState);

        if (getLevel().getBlockEntity(blockPos) instanceof DualHatchPartMachine newMachine) {
            newMachine.setFrontFacing(this.getFrontFacing());
            newMachine.setUpwardsFacing(this.getUpwardsFacing());
            for (int i = 0; i < this.tank.size(); i++) {
                newMachine.tank.getStorages()[i].set(FluidUtil.getStack(this.tank, i));
            }
        }
        return true;
    }

    ///////////////////////////////
    // ********** GUI ***********//
    ///////////////////////////////

    /** Creates the preview-style page used when a multiblock controller exposes this hatch. */

    @Override
    int getInventoryPageWidth() {
        int tanks = tankSlotsForInventory(getInventorySize());
        return 18 * (tanks + 1) + 16;
    }

    @Override
    int getInventoryPageHeight() {
        int tanks = tankSlotsForInventory(getInventorySize());
        return 18 * tanks + 16;
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget widget) {
        Player player = widget.getOpeningPlayer();

        int tanks = tankSlotsForInventory(getInventorySize());
        UIElement root = UITemplate.setBounds(new UIElement(), 0, 0,
                getInventoryPageWidth(), getInventoryPageHeight());
        UIElement container = UITemplate.setBounds(new UIElement(), 4, 4,
                18 * (tanks + 1) + 8, 18 * tanks + 8);
        container.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));

        int index = 0;
        for (int y = 0; y < tanks; y++) {
            for (int x = 0; x < tanks; x++) {
                container.addChild(createItemSlot(index++, 4 + x * 18, 4 + y * 18));
            }
        }

        index = 0;
        for (int y = 0; y < tanks; y++) {
            container.addChild(createFluidSlot(player, index++, 4 + tanks * 18, 4 + y * 18));
        }

        root.addChild(container);
        return root;
    }

    private GTItemSlotElement createItemSlot(int slot, int x, int y) {
        GTItemSlotElement slotElement = new GTItemSlotElement(getInventory().storage, slot)
                .setCanPutItems(io.support(IO.IN))
                .setCanTakeItems(true)
                .setBackgroundTexture(GuiTextures.SLOT)
                .setIngredientIO(io.support(IO.IN) ? GTXEIHelper.input() : GTXEIHelper.output());
        return UITemplate.setBounds(slotElement, x, y, 18, 18);
    }

    private GTFluidSlotElement createFluidSlot(Player player, int tankIndex, int x, int y) {
        GTFluidSlotElement fluidSlot = new GTFluidSlotElement()
                .setFluidTank(tank.getStorages()[tankIndex], 0)
                .setShowAmount(true)
                .setAllowClickFilled(true)
                .setAllowClickDrained(io.support(IO.IN))
                .setIngredientIO(GTXEIHelper.none())
                .setBackgroundTexture(GuiTextures.FLUID_SLOT);
        fluidSlot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && player.level().isClientSide() &&
                    FluidContainerSlotInteraction.hasFluidContainer(player.containerMenu.getCarried())) {

                rpcToServer("clickFluidSlot", tankIndex, event.isShiftDown());
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return UITemplate.setBounds(fluidSlot, x, y, 18, 18);
    }

    @RPCMethod
    @ApiStatus.Internal
    public void clickFluidSlot(RPCSender sender, int tankIndex, boolean shiftDown) {
        var player = sender.asPlayer();
        if (player == null || tankIndex < 0 || tankIndex >= tank.getStorages().length) return;
        new FluidContainerSlotInteraction(tank.getStorages()[tankIndex], true, io.support(IO.IN)).click(player, shiftDown);
    }

    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        configuratorPanel.attachConfigurators(new WorkingEnabledConfigurator(
                this));
        if (io != IO.IN) {
            return;
        }
        DistinctPartConfigurator.attachConfigurators(configuratorPanel, this);
        if (isHasCircuitSlot() && isCircuitSlotEnabled()) {
            configuratorPanel.attachConfigurators(new CircuitFancyConfigurator(
                    this));
        }
    }

    /** Keeps the legacy controller page as a preview while retaining Dual Hatch controls and grouping. */

    /**
     * Adapts the inherited legacy Fancy machine metadata to an LDLib2 page without making the machine implement two
     * incompatible Fancy provider contracts.
     */
}
