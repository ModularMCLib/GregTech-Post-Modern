package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.item.component.IInteractionItem;
import com.modularmc.gtpm.common.machine.storage.CrateMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelReader;

public class TapeBehaviour implements IInteractionItem {

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        if (player != null && player.isCrouching() &&
                level.getBlockEntity(context.getClickedPos()) instanceof CrateMachine crate && !crate.isTaped()) {
            return crate.getBlockState().useItemOn(stack, level, player, context.getHand(), context.getHitResult())
                    .result();
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean sneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return true;
    }
}
