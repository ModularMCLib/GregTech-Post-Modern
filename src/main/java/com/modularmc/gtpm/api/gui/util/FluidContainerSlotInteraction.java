package com.modularmc.gtpm.api.gui.util;

import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import org.jspecify.annotations.NullMarked;

/**
 * Executes the authoritative cursor-container transaction for one independently exposed fluid slot.
 *
 * @param fluidTank         single-slot fluid handler receiving or supplying the container fluid
 * @param allowClickFilled  whether stored fluid may fill cursor containers
 * @param allowClickDrained whether cursor containers may empty into the handler
 */
@NullMarked
public record FluidContainerSlotInteraction(ResourceHandler<FluidResource> fluidTank, boolean allowClickFilled,
                                            boolean allowClickDrained) {

    /** Checks one carried item for a fluid capability, including empty containers. */
    public static boolean hasFluidContainer(ItemStack stack) {
        return !stack.isEmpty() && ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM) != null;
    }

    /**
     * Commits one normal or Shift interaction with its cursor and inventory changes in one transaction.
     */
    public void click(ServerPlayer player, boolean shiftDown) {
        var cursor = ItemAccess.forPlayerCursor(player, player.containerMenu);
        int attempts = shiftDown ? cursor.getAmount() : 1;
        var input = cursor.getResource();
        if (input.isEmpty()) return;

        boolean filling = allowClickFilled;
        ResourceStack<FluidResource> first = null;
        try (var transaction = Transaction.openRoot()) {
            var pending = ItemResource.EMPTY;
            int count = 0;
            for (int i = 0; i < attempts; i++) {
                // A single container can change item type. Keep the other inputs on the cursor until committed.
                var single = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, input.toStack()));
                var container = ItemAccess.forHandlerIndexStrict(single, 0);
                var fluids = container.getCapability(Capabilities.Fluid.ITEM);
                if (fluids == null) break;
                var moved = filling ? ResourceHandlerUtil.moveFirst(fluidTank, fluids, fluid -> true,
                        Integer.MAX_VALUE, transaction) : null;
                if (moved == null && allowClickDrained && (first == null || !filling)) {
                    filling = false;
                    moved = ResourceHandlerUtil.moveFirst(fluids, fluidTank, fluid -> true, Integer.MAX_VALUE, transaction);
                }
                if (moved == null) break;
                if (first == null) first = moved;
                if (cursor.extract(input, 1, transaction) != 1) return;

                var result = container.getResource();
                if (!pending.isEmpty() && !pending.equals(result)) {
                    PlayerInventoryWrapper.of(player).placeItemBackInInventory(pending, count, transaction);
                    count = 0;
                }
                pending = result;
                count += container.getAmount();
            }
            if (first == null) return;
            // Player cursor access sends overflow to inventory and drops any remainder on root commit.
            if (!pending.isEmpty()) cursor.insert(pending, count, transaction);
            transaction.commit();
        }

        var fluid = first.resource().toStack(first.amount());
        SoundEvent sound = fluid.getFluidType().getSound(fluid,
                filling ? SoundActions.BUCKET_FILL : SoundActions.BUCKET_EMPTY);
        if (sound == null) sound = filling ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY;
        player.level().playSound(null, player, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.containerMenu.broadcastChanges();
    }
}
