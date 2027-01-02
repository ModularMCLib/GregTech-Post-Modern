package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.item.component.IInteractionItem;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.datacomponents.BindingData;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class DataItemBehavior implements IInteractionItem {

    public static final DataItemBehavior INSTANCE = new DataItemBehavior();

    protected DataItemBehavior() {}

    @Override
    public InteractionResult use(ItemStack item, Level level, Player player,
                                                  InteractionHand usedHand) {
        if (player.isShiftKeyDown()) {
            ItemStack stack = player.getItemInHand(usedHand);
            var permissionLevel = PermissionLevel.ALL;
            for (var levelToCheck : PermissionLevel.values()) {
                if (!player.permissions().hasPermission(new Permission.HasCommandLevel(levelToCheck))) break;
                permissionLevel = levelToCheck;
            }

            stack.set(GTDataComponents.BINDING_DATA, new BindingData(permissionLevel, player.getUUID()));
            return InteractionResult.SUCCESS;
        }
        return IInteractionItem.super.use(item, level, player, usedHand);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack itemStack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;
        ICoverable coverable = GTCapabilityHelper.getCoverable(context.getLevel(), context.getClickedPos(),
                context.getClickedFace());
        Object receiver = coverable == null ? null : coverable.getCoverAtSide(context.getClickedFace());
        if (!(receiver instanceof IDataStickInteractable)) {
            receiver = MetaMachine.getMachine(context.getLevel(), context.getClickedPos());
            if (receiver != null && !(receiver instanceof IDataStickInteractable)) return InteractionResult.PASS;
        }
        if (receiver instanceof IDataStickInteractable interactable &&
                !(context.isSecondaryUseActive() && itemStack.has(GTDataComponents.RESEARCH_ITEM))) {
            if (!MachineInteractions.canUseDataStick(context, interactable)) return InteractionResult.FAIL;
            return context.isSecondaryUseActive() ? interactable.onDataStickShiftUse(player, itemStack) :
                    interactable.onDataStickUse(player, itemStack);
        }
        return context.getLevel().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }
}
