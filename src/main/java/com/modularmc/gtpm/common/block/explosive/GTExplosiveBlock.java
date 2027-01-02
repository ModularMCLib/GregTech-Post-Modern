package com.modularmc.gtpm.common.block.explosive;

import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.common.entity.GTExplosiveEntity;

import com.modularmc.gtpm.common.item.behavior.LighterBehavior;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

@TransPrefix(valuePrefix = "block.gtpm.explosive")
@VariantEnUS(id = "breaking_tooltip", value = "Primes explosion when mined, sneak mine to pick back up")
@VariantZhCN(id = "breaking_tooltip", value = "破坏它会引爆火药，潜行挖掘以重新拾取")
@VariantEnUS(id = "lighting_tooltip", value = "Cannot be lit with Redstone")
@VariantZhCN(id = "lighting_tooltip", value = "无法用红石信号引爆")
public abstract class GTExplosiveBlock extends Block implements IAddInformation {

    private final boolean canRedstoneActivate;
    private final boolean explodeOnMine;
    private final int fuseLength;

    /**
     * @param canRedstoneActivate whether redstone signal can prime this explosive
     * @param explodeOnMine       whether mining this block should prime it (sneak mine to drop normally)
     * @param fuseLength          explosion countdown after priming. Vanilla TNT is 80.
     */
    public GTExplosiveBlock(BlockBehaviour.Properties properties, boolean canRedstoneActivate, boolean explodeOnMine,
                            int fuseLength) {
        super(properties.isValidSpawn((state, level, pos, ent) -> false).explosionResistance(1.0f));
        this.canRedstoneActivate = canRedstoneActivate;
        this.explodeOnMine = explodeOnMine;
        this.fuseLength = fuseLength;
    }

    protected abstract GTExplosiveEntity createEntity(@NotNull Level world, @NotNull BlockPos pos,
                                                      @Nullable LivingEntity exploder);

    @Override
    public boolean isCollisionShapeFullBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean canDropFromExplosion(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return false;
    }

    @Override
    public boolean onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction face,
                                @Nullable LivingEntity igniter) {
        if (!(level instanceof ServerLevel server) || !server.getGameRules().get(GameRules.TNT_EXPLODES)) return false;
        GTExplosiveEntity entity = createEntity(server, pos, igniter);
        entity.setFuse(fuseLength);
        if (!server.addFreshEntity(entity)) return false;
        server.playSound(null, entity, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0f, 1.0f);
        server.gameEvent(entity, GameEvent.PRIME_FUSE, pos);
        return true;
    }

    @Override
    public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
        if (!level.getGameRules().get(GameRules.TNT_EXPLODES)) return;
        GTExplosiveEntity entity = createEntity(level, pos, explosion.getIndirectSourceEntity());
        entity.setFuse(level.getRandom().nextInt(fuseLength / 4) + fuseLength / 8);
        level.addFreshEntity(entity);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        // GT lighters handle both ignition and fuel in their own item-use transaction.
        if (stack.getItem() instanceof IComponentItem item &&
                item.getComponents().stream().anyMatch(LighterBehavior.class::isInstance)) {
            return InteractionResult.PASS;
        }
        if (stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT)) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!onCaughtFire(state, level, pos, hit.getDirection(), player)) return InteractionResult.FAIL;
            level.removeBlock(pos, false);
            if (stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
            } else {
                stack.consume(1, player);
            }
            return InteractionResult.CONSUME;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (explodeOnMine && !player.isShiftKeyDown()) {
            onCaughtFire(state, level, pos, null, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                             InsideBlockEffectApplier effects, boolean precise) {
        super.entityInside(state, level, pos, entity, effects, precise);
        if (entity instanceof Arrow arrow && arrow.isOnFire() &&
                onCaughtFire(state, level, pos, null, arrow.getOwner() instanceof LivingEntity living ? living : null)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (canRedstoneActivate && level.hasNeighborSignal(pos) && onCaughtFire(state, level, pos, null, null)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (explodeOnMine && params.getLevel().getGameRules().get(GameRules.TNT_EXPLODES)) {
            Entity player = params.getOptionalParameter(LootContextParams.THIS_ENTITY);
            if (player != null && !player.isShiftKeyDown()) {
                return Collections.emptyList();
            }
        }

        return super.getDrops(state, params);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation,
                                boolean movedByPiston) {
        if (canRedstoneActivate && level.hasNeighborSignal(pos) && onCaughtFire(state, level, pos, null, null)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        if (explodeOnMine) {
            tooltip.add(Component.translatable("block.gtpm.explosive.breaking_tooltip"));
        }
        if (!canRedstoneActivate) {
            tooltip.add(Component.translatable("block.gtpm.explosive.lighting_tooltip"));
        }
    }
}
