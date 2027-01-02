package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.item.component.IAbilityItem;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.api.item.component.IDurabilityBar;
import com.modularmc.gtpm.api.item.component.IInteractionItem;
import com.modularmc.gtpm.common.block.explosive.GTExplosiveBlock;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.utils.GradientUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import it.unimi.dsi.fastutil.ints.IntIntPair;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

@TransPrefix(valuePrefix = "behaviour.lighter")
@VariantEnUS(id = "fluid.tooltip", value = "Can light things on fire with Butane or Propane")
@VariantZhCN(id = "fluid.tooltip", value = "可使用丙烷或丁烷来生火")
@VariantEnUS(id = "tooltip.description", value = "Can light things on fire")
@VariantZhCN(id = "tooltip.description", value = "可以点火")
@VariantEnUS(id = "tooltip.usage", value = "Shift-right click to open/close")
@VariantZhCN(id = "tooltip.usage", value = "潜行右击以开/关")
@VariantEnUS(id = "uses", value = "Remaining uses: %d")
@VariantZhCN(id = "uses", value = "剩余次数：%d")
@NullMarked
public class LighterBehavior implements IDurabilityBar, IInteractionItem, IAddInformation, IAbilityItem {

    private static final IntIntPair DURABILITY_BAR_COLORS = GradientUtil.getGradient(0xF07F1D, 10);
    private final boolean usesFluid;
    private final boolean hasMultipleUses;
    private final boolean canOpen;
    private Supplier<ItemStack> destroyItem = () -> ItemStack.EMPTY;

    private int maxUses = 0;

    public LighterBehavior(boolean useFluid, boolean hasMultipleUses, boolean canOpen, Supplier<ItemStack> destroyItem,
                           int maxUses) {
        this(useFluid, hasMultipleUses, canOpen);
        this.maxUses = maxUses;
        this.destroyItem = destroyItem;
    }

    public LighterBehavior(boolean useFluid, boolean hasMultipleUses, boolean canOpen) {
        this.usesFluid = useFluid;
        this.hasMultipleUses = hasMultipleUses;
        this.canOpen = canOpen;
    }

    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility action) {
        return ItemAbilities.DEFAULT_FLINT_ACTIONS.contains(action);
    }

    @Override
    public InteractionResult use(ItemStack item, Level level, Player player, InteractionHand usedHand) {
        if (!canOpen || !player.isSecondaryUseActive()) {
            return IInteractionItem.super.use(item, level, player, usedHand);
        }
        item.update(GTDataComponents.LIGHTER_OPEN, false, isOpen -> !isOpen);
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack itemStack, UseOnContext context) {
        var player = context.getPlayer();
        if (canOpen && !itemStack.getOrDefault(GTDataComponents.LIGHTER_OPEN, false) ||
                player != null && player.isSecondaryUseActive()) return InteractionResult.PASS;

        boolean client = context.getLevel().isClientSide();
        if (!useFuel(player, itemStack, client, () -> igniteBlock(context))) return InteractionResult.PASS;
        return client ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    private static boolean igniteBlock(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TntBlock || state.getBlock() instanceof GTExplosiveBlock) {
            if (level.isClientSide()) return true;
            if (!state.onCaughtFire(level, pos, clickedFace, player)) return false;
            level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL_IMMEDIATE);
            return true;
        }

        var lit = state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, level.isClientSide());
        BlockPos target = lit == null ? pos.relative(clickedFace) : pos;
        if (lit == null) {
            if (!BaseFireBlock.canBePlacedAt(level, target, context.getHorizontalDirection())) return false;
            lit = BaseFireBlock.getState(level, target);
        }
        if (!level.isClientSide()) {
            if (!level.setBlock(target, lit, Block.UPDATE_ALL_IMMEDIATE)) return false;
            boolean placed = !target.equals(pos);
            level.gameEvent(player, placed ? GameEvent.BLOCK_PLACE : GameEvent.BLOCK_CHANGE, target);
            if (placed && player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, target, context.getItemInHand());
            }
        }
        level.playSound(player, target, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS,
                1.0F, level.getRandom().nextFloat() * 0.4F + 0.8F);
        return true;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player,
                                                  LivingEntity interactionTarget, InteractionHand usedHand) {
        if (!(interactionTarget instanceof Creeper creeper) || player.isShiftKeyDown() ||
                canOpen && !stack.getOrDefault(GTDataComponents.LIGHTER_OPEN, false)) return InteractionResult.PASS;

        Level level = player.level();
        if (!consumeFuel(player, stack)) return InteractionResult.PASS;
        level.playSound(player, creeper, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS,
                1.0F, level.getRandom().nextFloat() * 0.4F + 0.8F);
        if (!level.isClientSide()) creeper.ignite();
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    public boolean consumeFuel(@Nullable Player player, ItemStack stack) {
        return useFuel(player, stack, player != null && player.level().isClientSide(), () -> true);
    }

    private boolean useFuel(@Nullable Player player, ItemStack stack, boolean client, BooleanSupplier ignite) {
        if (player != null && player.isCreative()) return ignite.getAsBoolean();

        if (usesFluid) {
            // A lighter never changes item type. Keep its component exchange pending until ignition succeeds.
            var handler = ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
            try (var transaction = Transaction.openRoot()) {
                if (ResourceHandlerUtil.extractFirst(handler, fluid -> true, 1, transaction) == null ||
                        !ignite.getAsBoolean()) return false;
                if (!client) transaction.commit();
            }
            return true;
        }

        int usesLeft = getUsesLeft(stack) - 1;
        if (usesLeft < 0 || !ignite.getAsBoolean()) return false;
        if (client) return true;
        if (hasMultipleUses && usesLeft > 0) {
            stack.set(DataComponents.DAMAGE, maxUses - usesLeft);
        } else {
            stack.shrink(1);
            if (hasMultipleUses && player != null) {
                ItemStack brokenStack = destroyItem.get();
                if (!player.addItem(brokenStack)) player.drop(brokenStack, true);
            }
        }
        return true;
    }

    private int getUsesLeft(ItemStack stack) {
        return hasMultipleUses ? maxUses - stack.getOrDefault(DataComponents.DAMAGE, 0) : stack.getCount();
    }

    @Override
    public float getDurabilityForDisplay(ItemStack stack) {
        if (usesFluid) {
            var handler = ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
            if (handler == null) return 0.0f;
            return (float) handler.getAmountAsLong(0) / handler.getCapacityAsLong(0, FluidResource.EMPTY);
        }
        return hasMultipleUses ? (float) getUsesLeft(stack) / maxUses : 0.0f;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return usesFluid || hasMultipleUses;
    }

    @Override
    public boolean showEmptyBar(ItemStack itemStack) {
        return usesFluid || hasMultipleUses;
    }

    @Override
    public @Nullable IntIntPair getDurabilityColorsForDisplay(ItemStack itemStack) {
        if (hasMultipleUses && usesFluid) {
            return DURABILITY_BAR_COLORS;
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        tooltipComponents.add(Component
                .translatable(usesFluid ? "behaviour.lighter.fluid.tooltip" : "behaviour.lighter.tooltip.description"));
        tooltipComponents.add(Component.translatable("behaviour.lighter.tooltip.usage"));
        if (hasMultipleUses && !usesFluid) {
            tooltipComponents.add(Component.translatable("behaviour.lighter.uses", getUsesLeft(stack)));
        }
    }
}
