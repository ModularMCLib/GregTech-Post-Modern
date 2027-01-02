package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.item.datacomponents.CreativeMachineInfo;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.gui.creative.CreativeMachinePage;
import com.modularmc.gtpm.common.machine.storage.QuantumStorageMachine.CreativeSource;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.InfiniteResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import lombok.Getter;

import java.util.List;

@TransPrefix(valuePrefix = "gtpm.creative.tank")
public class CreativeTankMachine extends QuantumTankMachine implements CreativeSource {

    @VariantEnUS(id = "mbpc", value = "mB per Cycle")
    @VariantZhCN(id = "mbpc", value = "每次输出量（mB）")
    @VariantEnUS(id = "fluid", value = "Fluid")
    @VariantZhCN(id = "fluid", value = "流体")
    @Getter
    @SaveField
    @SyncBoth
    private long mBPerCycle = 1000;
    @VariantEnUS(id = "tpc", value = "Ticks per Cycle")
    @VariantZhCN(id = "tpc", value = "输出间隔（tick）")
    @Getter
    @SaveField
    @SyncBoth
    private int ticksPerCycle = 1;

    public CreativeTankMachine(BlockEntityCreationInfo info) {
        super(info, 1);
    }

    @Override
    public long outputPerCycle() {
        return mBPerCycle;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            autoOutput.setTicksPerCycle(ticksPerCycle);
        }
    }

    @Override
    public long getStoredAmount() {
        return Math.ceilDiv(mBPerCycle, ticksPerCycle);
    }

    @RPCMethod
    public void setCreativeTankFluid(FluidStack fluid) {
        stored = fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(FluidType.BUCKET_VOLUME);
        contentsChanged();
    }

    private InteractionResult updateStored(FluidStack fluid) {
        setCreativeTankFluid(fluid);
        return InteractionResult.SUCCESS;
    }

    @ServerFieldChangeListener(fieldName = "ticksPerCycle")
    private void onTicksPerCycleChanged(int oldValue, int newValue) {
        autoOutput.setTicksPerCycle(newValue);
    }

    @Override
    public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        var heldItem = context.getItemInHand();
        var player = context.getPlayer();
        if (context.getClickedFace() == getFrontFacing() && !isRemote()) {
            if (!stored.isEmpty()) {
                var container = ItemAccess.forPlayerInteraction(player, context.getHand()).oneByOne()
                        .getCapability(Capabilities.Fluid.ITEM);
                if (container == null) return InteractionResult.PASS;
                var source = new InfiniteResourceHandler<>(FluidResource.of(stored));
                if (ResourceHandlerUtil.moveFirst(source, container, fluid -> true, Integer.MAX_VALUE, null) != null) {
                    return InteractionResult.SUCCESS;
                }
            }
            FluidStack fluid = FluidUtil.getFirstStackContained(heldItem);
            return fluid.isEmpty() ? InteractionResult.PASS : updateStored(fluid);
        }
        return super.onUseWithItem(context);
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        if (context.getClickedFace() == getFrontFacing() && !isRemote()) {
            if (context.getPlayer().isCrouching() && !stored.isEmpty()) {
                return updateStored(FluidStack.EMPTY);
            }
            return InteractionResult.PASS;
        }
        return super.onUse(context);
    }

    private GTPhantomFluidSlotElement createStoredFluidSlot(Player player, MachineUIHolder holder) {
        GTPhantomFluidSlotElement slot = new GTPhantomFluidSlotElement(this::getStored,
                fluid -> setStoredFluid(player, holder, fluid), () -> FluidType.BUCKET_VOLUME) {

            @Override
            public void screenTick() {
                refreshFromSupplier();
                setShowAmount(false);
                super.screenTick();
            }
        };
        slot.setBackgroundTexture(GuiTextures.FLUID_SLOT);
        slot.setShowAmount(false);
        slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (!player.level().isClientSide()) {
                return;
            }
            if (event.button == 0 || event.button == 1) {
                FluidStack fluid = FluidUtil.getFirstStackContained(player.containerMenu.getCarried())
                        .copyWithAmount(FluidType.BUCKET_VOLUME);
                slot.setFluid(fluid);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return slot;
    }

    IFancyConfiguratorButton.Toggle createWorkingEnabledConfigurator() {
        return new IFancyConfiguratorButton.Toggle(
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0, 1, 0.5),
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0.5, 1, 0.5),
                this::isWorkingEnabled,
                (event, pressed) -> {
                    setWorkingEnabled(pressed);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                })
                .setTooltipsSupplier(pressed -> List.of(Component.translatable(
                        pressed ? "behaviour.soft_hammer.enabled" : "behaviour.soft_hammer.disabled")));
    }

    private void setStoredFluid(Player player, MachineUIHolder holder, FluidStack fluid) {
        setCreativeTankFluid(fluid);
        if (player.level().isClientSide()) {
            FluidStack storedFluid = fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(FluidType.BUCKET_VOLUME);
            holder.getMachine().rpcToServer("setCreativeTankFluid", storedFluid);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter componentInput) {
        super.applyImplicitComponents(componentInput);
        CreativeMachineInfo info = componentInput.get(GTDataComponents.CREATIVE_MACHINE_INFO);
        if (info != null) {
            mBPerCycle = info.outputPerCycle();
            ticksPerCycle = info.ticksPerCycle();
        }
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(GTDataComponents.CREATIVE_MACHINE_INFO, new CreativeMachineInfo(mBPerCycle, ticksPerCycle));
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        var slot = createStoredFluidSlot(shell.getOpeningPlayer(), shell.getHolder(this));
        var page = CreativeMachinePage.storage(slot, "gtpm.creative.tank.fluid",
                this::isWorkingEnabled, this::setWorkingEnabled);
        page.output("gtpm.creative.tank.mbpc", () -> mBPerCycle, value -> mBPerCycle = value);
        page.interval("gtpm.creative.tank.tpc", this::getTicksPerCycle, value -> ticksPerCycle = value);
        return page;
    }

    @Override
    public int getPageWidth() {
        return CreativeMachinePage.STORAGE_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return CreativeMachinePage.STORAGE_HEIGHT;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        configuratorPanel.attachConfigurators(createWorkingEnabledConfigurator());
    }
}
