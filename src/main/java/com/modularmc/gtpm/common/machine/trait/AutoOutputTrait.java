package com.modularmc.gtpm.common.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.item.tool.GTToolType;
import com.modularmc.gtpm.api.item.tool.GridHighlightTexture;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.DirectionalAutoOutputMachine;
import com.modularmc.gtpm.api.machine.trait.*;
import com.modularmc.gtpm.api.machine.trait.feature.IFrontFacingTrait;
import com.modularmc.gtpm.api.machine.trait.feature.IInteractionTrait;
import com.modularmc.gtpm.api.machine.trait.feature.IRenderingTrait;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.common.team.MachinePort;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;
import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.gtpm.utils.ISubscription;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "machine.basic.input_from_output_side.allow",
                                source = "Allow Input from Output Side: ",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "允许从输出面输入：")),
                       @Variant(id = "machine.basic.input_from_output_side.disallow",
                                source = "Disallow Input from Output Side: ",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "禁止从输出面输入：")),
                       @Variant(id = "machine.drum.disable_output",
                                source = "Will not drain Fluid",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "不排出液体")),
                       @Variant(id = "machine.drum.enable_output",
                                source = "Will drain Fluid to downward adjacent Tanks",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "将液体排到底面相邻的容器中")),
                       @Variant(id = "creative.activity.on",
                                source = "Active",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已激活")),
                       @Variant(id = "creative.activity.off",
                                source = "Not active",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "未激活")),
               })
public class AutoOutputTrait extends MachineTrait implements DirectionalAutoOutputMachine, IRenderingTrait,
                             IInteractionTrait,
                             IFrontFacingTrait {

    public static final MachineTraitType<AutoOutputTrait> TYPE = new MachineTraitType<>(AutoOutputTrait.class);

    @Getter
    protected final List<IItemHandler> itemHandlers;
    @Getter
    protected final List<IFluidHandler> fluidHandlers;

    @SaveField
    @SyncBoth
    @RerenderOnChanged
    protected @Nullable Direction itemOutputDirection, fluidOutputDirection;
    @Getter
    @SaveField
    @SyncBoth
    @RerenderOnChanged
    protected boolean autoOutputItems = false;
    @Getter
    @SaveField
    @SyncBoth
    @RerenderOnChanged
    protected boolean autoOutputFluids = false;
    @SaveField
    @SyncBoth
    protected boolean allowItemInputFromOutputSide = false;
    @SaveField
    @SyncBoth
    protected boolean allowFluidInputFromOutputSide = false;

    @Setter
    @Getter
    protected int ticksPerCycle = 5;
    @Setter
    protected Predicate<@Nullable Direction> itemOutputDirectionValidator = $ -> true;
    @Setter
    protected Predicate<@Nullable Direction> fluidOutputDirectionValidator = $ -> true;
    protected @Nullable TickableSubscription itemOutputSub, fluidOutputSub;
    private final ObjectArrayList<ISubscription> subscriptions = new ObjectArrayList<>();
    private boolean listening;
    private final boolean useDefaultToolHandlers;

    public AutoOutputTrait(List<IItemHandler> itemHandlers, List<IFluidHandler> fluidHandlers,
                           boolean useDefaultToolHandlers) {
        super();

        this.itemHandlers = itemHandlers.stream().filter(h -> {
            if (h.getSlots() == 0) return false;
            if (h instanceof ICapabilityTrait cap) return cap.canCapOutput();
            return true;
        }).toList();
        this.fluidHandlers = fluidHandlers.stream().filter(h -> {
            if (h.getTanks() == 0) return false;
            if (h instanceof ICapabilityTrait cap) return cap.canCapOutput();
            return true;
        }).toList();
        this.useDefaultToolHandlers = useDefaultToolHandlers;
    }

    public AutoOutputTrait(List<IItemHandler> itemHandlers, List<IFluidHandler> fluidHandlers) {
        this(itemHandlers, fluidHandlers, true);
    }

    @Override
    public MachineTraitType<AutoOutputTrait> getTraitType() {
        return TYPE;
    }

    public static AutoOutputTrait ofItems(IItemHandler... itemHandlers) {
        return new AutoOutputTrait(Arrays.asList(itemHandlers), List.of());
    }

    public static AutoOutputTrait ofFluids(IFluidHandler... fluidHandlers) {
        return new AutoOutputTrait(List.of(), Arrays.asList(fluidHandlers));
    }

    @Override
    public void onMachineLoad() {
        super.onMachineLoad();

        Direction defaultOutputDirection = getMachine().hasFrontFacing() ? getMachine().getFrontFacing().getOpposite() :
                Direction.UP;
        if (itemOutputDirection == null) {
            this.itemOutputDirection = defaultOutputDirection;
        }
        if (fluidOutputDirection == null) {
            this.fluidOutputDirection = defaultOutputDirection;
        }

        if (listening || isRemote()) return;
        listening = true;
        getMachine().scheduleForNextServerTick(() -> {
            updateItemOutputSubscription();
            updateFluidOutputSubscription();
        });
        for (var handler : itemHandlers) {
            if (handler instanceof NotifiableItemStackHandler notifiable)
                subscriptions.add(notifiable.addChangedListener(this::updateItemOutputSubscription));
        }
        for (var handler : fluidHandlers) {
            if (handler instanceof NotifiableFluidTank notifiable)
                subscriptions.add(notifiable.addChangedListener(this::updateFluidOutputSubscription));
        }
    }

    @Override
    public void onMachineUnload() {
        listening = false;
        stopItemOutput();
        stopFluidOutput();
        subscriptions.forEach(ISubscription::unsubscribe);
        subscriptions.clear();
        super.onMachineUnload();
    }

    @Override
    public void onMachineNeighborChanged(Block block, BlockPos fromPos, boolean isMoving) {
        updateItemOutputSubscription();
        updateFluidOutputSubscription();
    }

    @Override
    public boolean supportsAutoOutputItems() {
        return !itemHandlers.isEmpty();
    }

    @Override
    public boolean supportsAutoOutputFluids() {
        return !fluidHandlers.isEmpty();
    }

    @Override
    public @Nullable Direction getItemOutputDirection() {
        return supportsAutoOutputItems() ? itemOutputDirection : null;
    }

    @Override
    public @Nullable Direction getFluidOutputDirection() {
        return supportsAutoOutputFluids() ? fluidOutputDirection : null;
    }

    @Override
    public boolean allowsItemInputFromOutputSide() {
        return allowItemInputFromOutputSide;
    }

    @Override
    public boolean allowsFluidInputFromOutputSide() {
        return allowFluidInputFromOutputSide;
    }

    @Override
    public void setAllowItemInputFromOutputSide(boolean allow) {
        this.allowItemInputFromOutputSide = allow;
    }

    @Override
    public void setAllowFluidInputFromOutputSide(boolean allow) {
        this.allowFluidInputFromOutputSide = allow;
    }

    @Override
    public void setAllowAutoOutputItems(boolean allow) {
        if (supportsAutoOutputItems()) {
            this.autoOutputItems = allow;
            updateItemOutputSubscription();
        }
    }

    @Override
    public void setAllowAutoOutputFluids(boolean allow) {
        if (supportsAutoOutputFluids()) {
            this.autoOutputFluids = allow;
            updateFluidOutputSubscription();
        }
    }

    @Override
    public boolean canSetFluidOutputDirection(@Nullable Direction outputFacing) {
        return supportsAutoOutputFluids() && fluidOutputDirectionValidator.test(outputFacing) &&
                (!getMachine().hasFrontFacing() || getMachine().getFrontFacing() != outputFacing);
    }

    @Override
    public void setFluidOutputDirection(@Nullable Direction outputFacing) {
        if (canSetFluidOutputDirection(outputFacing)) {
            this.fluidOutputDirection = outputFacing;
            updateFluidOutputSubscription();
        }
    }

    @Override
    public boolean canSetItemOutputDirection(@Nullable Direction outputFacing) {
        return supportsAutoOutputItems() && itemOutputDirectionValidator.test(outputFacing) &&
                (!getMachine().hasFrontFacing() || getMachine().getFrontFacing() != outputFacing);
    }

    @Override
    public void setItemOutputDirection(@Nullable Direction outputFacing) {
        if (canSetItemOutputDirection(outputFacing)) {
            this.itemOutputDirection = outputFacing;
            updateItemOutputSubscription();
        }
    }

    // Only a source with a change listener can safely sleep when empty.
    private boolean hasItemSource() {
        for (var handler : itemHandlers) {
            if (!(handler instanceof NotifiableItemStackHandler storage) || !storage.isEmpty()) return true;
        }
        return false;
    }

    private boolean hasFluidSource() {
        for (var handler : fluidHandlers) {
            if (!(handler instanceof NotifiableFluidTank storage) || !storage.isEmpty()) return true;
        }
        return false;
    }

    private void stopItemOutput() {
        unsubscribe(itemOutputSub);
        itemOutputSub = null;
    }

    private void stopFluidOutput() {
        unsubscribe(fluidOutputSub);
        fluidOutputSub = null;
    }

    @ServerFieldChangeListener(fieldName = { "autoOutputItems", "itemOutputDirection" })
    protected void updateItemOutputSubscription() {
        var face = getItemOutputDirection();
        if (!listening || !isAutoOutputItems() || face == null || !hasItemSource()) {
            stopItemOutput();
        } else if (itemOutputSub == null && GTTransferUtils.hasAdjacentItemHandler(getLevel(), getBlockPos(), face)) {
            itemOutputSub = subscribeServerTick(null, this::autoOutputItems);
        }
    }

    @ServerFieldChangeListener(fieldName = { "autoOutputFluids", "fluidOutputDirection" })
    protected void updateFluidOutputSubscription() {
        var face = getFluidOutputDirection();
        if (!listening || !isAutoOutputFluids() || face == null || !hasFluidSource()) {
            stopFluidOutput();
        } else if (fluidOutputSub == null && GTTransferUtils.hasAdjacentFluidHandler(getLevel(), getBlockPos(), face)) {
            fluidOutputSub = subscribeServerTick(null, this::autoOutputFluids);
        }
    }

    protected void autoOutputItems() {
        if (getMachine().getOffsetTimer() % ticksPerCycle != 0) return;
        var face = getItemOutputDirection();
        if (face == null || !MachinePort.permits(getMachine(), face, "item", false)) return;
        var target = GTTransferUtils.getAdjacentItemHandler(getLevel(), getBlockPos(), face)
                .orElse(null);
        if (target == null) {
            stopItemOutput();
            return;
        }
        var filter = getMachine().getItemCapFilter(face, IO.OUT);
        for (var handler : itemHandlers) GTTransferUtils.transferItemsFiltered(handler, target, filter);
    }

    protected void autoOutputFluids() {
        if (getMachine().getOffsetTimer() % ticksPerCycle != 0) return;
        var face = getFluidOutputDirection();
        if (face == null || !MachinePort.permits(getMachine(), face, "fluid", false)) return;
        var target = GTTransferUtils.getAdjacentFluidHandler(getLevel(), getBlockPos(), face)
                .orElse(null);
        if (target == null) {
            stopFluidOutput();
            return;
        }
        var filter = getMachine().getFluidCapFilter(face, IO.OUT);
        for (var handler : fluidHandlers) GTTransferUtils.transferFluidsFiltered(handler, target, filter);
    }

    @Override
    public boolean isValidFrontFace(Direction direction) {
        return direction != getItemOutputDirection() && direction != getFluidOutputDirection();
    }

    @Override
    public boolean shouldRenderGridOverlay(Player player, BlockPos pos, BlockState state, ItemStack held,
                                           Set<GTToolType> toolTypes) {
        return toolTypes.contains(GTToolType.SCREWDRIVER) || toolTypes.contains(GTToolType.WRENCH);
    }

    @Override
    public @Nullable GridHighlightTexture getGridOverlayIcon(Player player, BlockPos pos, BlockState state,
                                                             Set<GTToolType> toolTypes, ItemStack held,
                                                             Direction side) {
        if (toolTypes.contains(GTToolType.WRENCH)) {
            if (!player.isShiftKeyDown()) {
                if (!getMachine().hasFrontFacing() || side != getMachine().getFrontFacing()) {
                    var canSwitchItemOutputToSide = supportsAutoOutputItems() &&
                            itemOutputDirectionValidator.test(side) && side != getItemOutputDirection();
                    var canSwitchFluidOutputToSide = supportsAutoOutputFluids() &&
                            fluidOutputDirectionValidator.test(side) && side != getFluidOutputDirection();
                    if (canSwitchItemOutputToSide || canSwitchFluidOutputToSide)
                        return GridHighlightTexture.TOOL_IO_FACING_ROTATION;
                }
            }
        }
        if (toolTypes.contains(GTToolType.SCREWDRIVER)) {
            if (side == getItemOutputDirection() || side == getFluidOutputDirection()) {
                if (player.isShiftKeyDown()) return GridHighlightTexture.TOOL_ALLOW_INPUT;
                return GridHighlightTexture.TOOL_AUTO_OUTPUT;
            }
        }
        return null;
    }

    @Override
    public Pair<GTToolType, InteractionResult> onToolClick(ExtendedUseOnContext context) {
        var toolType = context.getToolType();
        if (useDefaultToolHandlers) {
            if (toolType.contains(GTToolType.WRENCH)) {
                return Pair.of(GTToolType.WRENCH, onWrenchClick(context));
            }
            if (toolType.contains(GTToolType.SCREWDRIVER)) {
                return Pair.of(GTToolType.SCREWDRIVER, onScrewdriverClick(context));
            }
        }
        return IInteractionTrait.super.onToolClick(context);
    }

    private InteractionResult onWrenchClick(ExtendedUseOnContext context) {
        var gridSide = context.getGridSide();

        boolean hasChanged = false;
        if (!itemHandlers.isEmpty()) {
            if ((!getMachine().hasFrontFacing() || gridSide != getMachine().getFrontFacing()) &&
                    itemOutputDirectionValidator.test(gridSide)) {
                setItemOutputDirection(gridSide);
                hasChanged = true;
            }
        }
        if (!fluidHandlers.isEmpty()) {
            if ((!getMachine().hasFrontFacing() || gridSide != getMachine().getFrontFacing()) &&
                    fluidOutputDirectionValidator.test(gridSide)) {
                setFluidOutputDirection(gridSide);
                hasChanged = true;
            }
        }
        return hasChanged ? InteractionResult.sidedSuccess(isRemote()) : InteractionResult.PASS;
    }

    private InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var gridSide = context.getGridSide();

        boolean hasChanged = false;
        if (player.isShiftKeyDown()) {
            if (getItemOutputDirection() == gridSide) {
                setAllowItemInputFromOutputSide(!allowsItemInputFromOutputSide());
                player.displayClientMessage(Component
                        .translatable("gtpm.machine.basic.input_from_output_side." +
                                (allowsItemInputFromOutputSide() ? "allow" : "disallow"))
                        .append(Component.translatable("gtpm.creative.chest.item")), true);
                hasChanged = true;
            }

            if (getFluidOutputDirection() == gridSide) {
                setAllowFluidInputFromOutputSide(!allowsFluidInputFromOutputSide());
                player.displayClientMessage(Component
                        .translatable("gtpm.machine.basic.input_from_output_side." +
                                (allowsFluidInputFromOutputSide() ? "allow" : "disallow"))
                        .append(Component.translatable("gtpm.creative.tank.fluid")), true);
                hasChanged = true;
            }

        } else {
            if (getItemOutputDirection() == gridSide) {
                setAllowAutoOutputItems(!isAutoOutputItems());
                hasChanged = true;
            }
            if (getFluidOutputDirection() == gridSide) {
                setAllowAutoOutputFluids(!isAutoOutputFluids());
                hasChanged = true;
            }
        }
        return hasChanged ? InteractionResult.sidedSuccess(player.level().isClientSide) : InteractionResult.PASS;
    }
}
