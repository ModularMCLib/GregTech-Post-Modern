package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.item.datacomponents.LargeFluidContent;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.trait.ICapabilityTrait;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.trait.AutoOutputTrait;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.util.Util;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;

import it.unimi.dsi.fastutil.objects.Object2LongArrayMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public class QuantumTankMachine extends QuantumStorageMachine {

    public static Object2LongMap<MachineDefinition> TANK_CAPACITY = Util.make(new Object2LongArrayMap<>(),
            map -> map.defaultReturnValue(-1L));

    private static final int PAGE_WIDTH = 90;
    private static final int PAGE_HEIGHT = 63;

    private final FluidCache cache;
    @SyncToClient
    @SaveField
    private final CustomFluidTank lockedFluid;

    @Getter
    @SyncToClient
    @SaveField
    protected FluidStack stored = FluidStack.EMPTY;

    @SaveField
    @SyncToClient
    public final AutoOutputTrait autoOutput;

    public QuantumTankMachine(BlockEntityCreationInfo info, long maxAmount) {
        super(info, maxAmount);
        this.cache = attachTrait(new FluidCache());
        this.lockedFluid = new CustomFluidTank(1000);
        this.autoOutput = attachTrait(AutoOutputTrait.ofFluids(cache));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter componentInput) {
        super.applyImplicitComponents(componentInput);
        var storage = componentInput.getOrDefault(GTDataComponents.LARGE_FLUID_CONTENT, LargeFluidContent.EMPTY);
        stored = storage.stored().copyWithAmount(FluidType.BUCKET_VOLUME);
        storedAmount = storage.amount();
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!stored.isEmpty()) {
            components.set(GTDataComponents.LARGE_FLUID_CONTENT, new LargeFluidContent(stored, storedAmount));
        }
    }

    //////////////////////////////////////
    // ****** Capability ********//
    //////////////////////////////////////

    @Override
    public @Nullable ResourceHandler<ItemResource> getItemHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        if (side == getFrontFacing()) {
            return null;
        }
        return super.getItemHandlerCap(side, useCoverCapability);
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> getFluidHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        if (side == getFrontFacing()) {
            return null;
        }
        return super.getFluidHandlerCap(side, useCoverCapability);
    }

    @Override
    public boolean isWorkingEnabled() {
        return autoOutput.isAutoOutputFluids();
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {
        autoOutput.setAllowAutoOutputFluids(isWorkingAllowed);
    }

    //////////////////////////////////////
    // ******* Interaction *******//
    //////////////////////////////////////

    @Override
    public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        if (context.getClickedFace() == getFrontFacing() && !isRemote()) {
            if (FluidUtil.interactWithFluidHandler(context.getPlayer(), context.getHand(), context.getClickedPos(), cache, null)) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.onUseWithItem(context);
    }

    public boolean isLocked() {
        return !lockedFluid.isEmpty();
    }

    protected void setLocked(boolean locked) {
        if (!stored.isEmpty() && locked) {
            var copied = stored.copyWithAmount(FluidType.BUCKET_VOLUME);
            lockedFluid.set(copied);
        } else if (!locked) {
            lockedFluid.set(FluidStack.EMPTY);
        }
        syncDataHolder.markClientSyncFieldDirty("lockedFluid");
    }

    protected void setLocked(FluidStack fluid) {
        if (fluid.isEmpty()) setLocked(false);
        else if (stored.isEmpty()) lockedFluid.set(fluid);
        else if (stored.is(fluid.getFluid())) setLocked(true);
        syncDataHolder.markClientSyncFieldDirty("lockedFluid");
    }

    @RPCMethod
    public void setQuantumTankLockedFluid(FluidStack fluid) {
        setLocked(fluid);
    }

    @RPCMethod
    public void setQuantumTankLocked(boolean locked) {
        setLocked(locked);
    }

    public FluidStack getLockedFluid() {
        return FluidUtil.getStack(lockedFluid, 0);
    }

    //////////////////////////////////////
    // *********** GUI ***********//
    //////////////////////////////////////

    private static GTLabelElement createFluidAmountLabel() {
        GTLabelElement label = new GTLabelElement(8, 8, 76, 10, "gtpm.gui.fluid_amount", true);
        label.textStyle(style -> style
                .textColor(GTLabelElement.DISPLAY_TEXT_COLOR)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private GTLabelElement createFluidAmountValueLabel() {
        GTLabelElement label = new GTLabelElement(8, 18, 58, 10) {

            @Override
            public void screenTick() {
                setValue(Component.literal(FormattingUtil.formatBuckets(storedAmount)));
                super.screenTick();
            }
        };
        label.setValue(Component.literal(FormattingUtil.formatBuckets(storedAmount)));
        label.textStyle(style -> style
                .textColor(-1)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private GTFluidSlotElement createFluidSlot(Player player, MachineUIHolder holder) {
        GTFluidSlotElement fluidSlot = new GTFluidSlotElement()
                .setFluidTank(cache, 0)
                .setShowAmount(false)
                .setAllowClickFilled(true)
                .setAllowClickDrained(true)
                .setBackgroundTexture(GuiTextures.FLUID_SLOT);
        fluidSlot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == 0 && player.level().isClientSide() &&
                    FluidContainerSlotInteraction.hasFluidContainer(player.containerMenu.getCarried())) {
                boolean shiftDown = GTUtil.isShiftDown();
                holder.getMachine().rpcToServer("clickQuantumTankFluidSlot", shiftDown);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return UITemplate.setBounds(fluidSlot, 68, 23, 18, 18);
    }

    private GTPhantomFluidSlotElement createLockedFluidSlot(Player player, MachineUIHolder holder) {
        GTPhantomFluidSlotElement slot = new GTPhantomFluidSlotElement(this::getLockedFluid,
                fluid -> setLockedFluid(player, holder, fluid), () -> FluidType.BUCKET_VOLUME) {

            @Override
            public void screenTick() {
                refreshFromSupplier();
                setShowAmount(false);
                super.screenTick();
            }
        };
        slot.setBackgroundTexture(GuiTextures.SLOT_DARK);
        slot.setShowAmount(false);
        UITemplate.setBounds(slot, 68, 41, 18, 18);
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

    private IFancyConfiguratorButton.Toggle createWorkingEnabledConfigurator(Player player,
                                                                             MachineUIHolder holder) {
        return new IFancyConfiguratorButton.Toggle(
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0, 1, 0.5),
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0.5, 1, 0.5),
                this::isWorkingEnabled,
                (event, pressed) -> {
                    autoOutput.setAllowAutoOutputFluids(pressed);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                })
                .setTooltipsSupplier(pressed -> List.of(Component.translatable(
                        pressed ? "behaviour.soft_hammer.enabled" : "behaviour.soft_hammer.disabled")));
    }

    private void setLockedFluid(Player player, MachineUIHolder holder, FluidStack fluid) {
        setLocked(fluid);
        if (player.level().isClientSide()) {
            FluidStack locked = fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(FluidType.BUCKET_VOLUME);
            holder.getMachine().rpcToServer("setQuantumTankLockedFluid", locked);
        }
    }

    private void setLocked(Player player, MachineUIHolder holder, boolean locked) {
        setLocked(locked);
        if (player.level().isClientSide()) {
            holder.getMachine().rpcToServer("setQuantumTankLocked", locked);
        }
    }

    GTToggleButtonElement createVoidingButton() {
        return new GTToggleButtonElement(40, 41, 18, 18,
                GuiTextures.BUTTON_VOID, () -> isVoiding, value -> isVoiding = value)
                .setShouldUseBaseBackground()
                .setTooltipText("gtpm.gui.fluid_voiding_partial.tooltip");
    }

    @RPCMethod
    public void clickQuantumTankFluidSlot(RPCSender sender, boolean shiftDown) {
        var player = sender.asPlayer();
        if (player != null) new FluidContainerSlotInteraction(cache, true, true).click(player, shiftDown);
    }

    private final class FluidCache extends Storage<FluidResource> implements ICapabilityTrait.Fluids {

        public static final MachineTraitType<FluidCache> TYPE = new MachineTraitType<>(FluidCache.class);

        @Override
        public MachineTraitType<FluidCache> getTraitType() {
            return TYPE;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            return FluidResource.of(stored);
        }

        @Override
        protected void setResource(FluidResource resource) {
            stored = storedAmount == 0 ? FluidStack.EMPTY : resource.toStack(FluidType.BUCKET_VOLUME);
        }

        @Override
        protected boolean accepts(FluidResource resource) {
            return !isLocked() || resource.matches(getLockedFluid());
        }
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        Player player = shell.getOpeningPlayer();
        MachineUIHolder holder = shell.getHolder(this);
        UIElement root = UITemplate.setBounds(new UIElement(), 0, 0, PAGE_WIDTH, PAGE_HEIGHT);
        root.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));
        root.addChild(new GTImageElement(4, 4, 82, 55, GuiTextures.DISPLAY));
        root.addChild(createFluidAmountLabel());
        root.addChild(createFluidAmountValueLabel());
        root.addChild(createFluidSlot(player, holder));
        root.addChild(createLockedFluidSlot(player, holder));
        root.addChild(new GTToggleButtonElement(4, 41, 18, 18,
                GuiTextures.BUTTON_FLUID_OUTPUT, this.autoOutput::isAutoOutputFluids,
                autoOutput::setAllowAutoOutputFluids)
                .setShouldUseBaseBackground()
                .setTooltipText("gtpm.gui.fluid_auto_output.tooltip"));
        root.addChild(new GTToggleButtonElement(22, 41, 18, 18,
                GuiTextures.BUTTON_LOCK, this::isLocked,
                locked -> setLocked(player, holder, locked))
                .setShouldUseBaseBackground()
                .setTooltipText("gtpm.gui.fluid_lock.tooltip"));
        root.addChild(createVoidingButton());
        return root;
    }

    @Override
    public int getPageWidth() {
        return PAGE_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return PAGE_HEIGHT;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        Player player = configuratorPanel.getPlayer();
        MachineUIHolder holder = configuratorPanel.getHolder();
        configuratorPanel.attachConfigurators(createWorkingEnabledConfigurator(player, holder));
    }
}
