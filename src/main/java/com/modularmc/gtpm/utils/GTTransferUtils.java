package com.modularmc.gtpm.utils;

import com.modularmc.gtpm.api.capability.GTCapability;
import com.modularmc.gtpm.api.capability.IEnergyContainer;
import com.modularmc.gtpm.api.transfer.BulkResourceHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class GTTransferUtils {

    /**
     * Gets the FluidHandler from the adjacent block on the side connected to the caller
     *
     * @param level  Level of caller
     * @param pos    BlockPos of caller
     * @param facing Direction to get the FluidHandler from
     * @return the adjacent fluid capability, if available
     */
    public static Optional<ResourceHandler<FluidResource>> getAdjacentFluidHandler(Level level, BlockPos pos, Direction facing) {
        return Optional.ofNullable(level.getCapability(Capabilities.Fluid.BLOCK, pos.relative(facing), facing.getOpposite()));
    }

    // Same as above, but returns the presence
    public static boolean hasAdjacentFluidHandler(Level level, BlockPos pos, Direction facing) {
        return getAdjacentFluidHandler(level, pos, facing).isPresent();
    }

    /**
     * Get the ItemHandler Capability from the given block
     *
     * @param level Level of block
     * @param pos   BlockPos of block
     * @param side  Side of block
     * @return LazyOpt of ItemHandler of given block
     */
    public static Optional<ResourceHandler<ItemResource>> getItemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        return Optional.ofNullable(level.getCapability(Capabilities.Item.BLOCK, pos, side));
    }

    // Same as getAdjacentFluidHandler, but for ItemHandler
    public static Optional<ResourceHandler<ItemResource>> getAdjacentItemHandler(Level level, BlockPos pos, Direction facing) {
        return getItemHandler(level, pos.relative(facing), facing.getOpposite());
    }

    // Same as above, but returns the presence
    public static boolean hasAdjacentItemHandler(Level level, BlockPos pos, Direction facing) {
        return getAdjacentItemHandler(level, pos, facing).isPresent();
    }

    /**
     * Get the EnergyContainer Capability from the given block
     *
     * @param level Level of block
     * @param pos   BlockPos of block
     * @param side  Side of block
     * @return LazyOpt of ItemHandler of given block
     */
    public static Optional<IEnergyContainer> getEnergyContainer(Level level, BlockPos pos, @Nullable Direction side) {
        return Optional.ofNullable(level.getCapability(GTCapability.CAPABILITY_ENERGY_CONTAINER, pos, side));
    }

    // Same as getAdjacentFluidHandler, but for EnergyContainer
    public static Optional<IEnergyContainer> getAdjacentEnergyContainer(Level level, BlockPos pos, Direction facing) {
        return getEnergyContainer(level, pos.relative(facing), facing.getOpposite());
    }

    /** Move up to the requested number of mB, including tanks larger than one transfer. */
    public static long transferFluidsFiltered(ResourceHandler<FluidResource> source, ResourceHandler<FluidResource> dest,
                                              Predicate<FluidStack> filter, long limit) {
        return move(source, dest, resource -> resource.test(filter), limit);
    }

    public static void transferFluidsFiltered(ResourceHandler<FluidResource> source, ResourceHandler<FluidResource> dest,
                                              Predicate<FluidStack> filter) {
        transferFluidsFiltered(source, dest, filter, Long.MAX_VALUE);
    }

    /** Move up to the requested number of items, preferring slots of the same resource. */
    public static long transferItemsFiltered(ResourceHandler<ItemResource> source, ResourceHandler<ItemResource> dest,
                                             Predicate<ItemStack> filter, long limit) {
        return move(source, dest, resource -> resource.test(filter), limit);
    }

    public static void transferItemsFiltered(ResourceHandler<ItemResource> source, ResourceHandler<ItemResource> dest,
                                             Predicate<ItemStack> filter) {
        transferItemsFiltered(source, dest, filter, Long.MAX_VALUE);
    }

    private static <R extends Resource> long move(ResourceHandler<R> source, ResourceHandler<R> dest,
                                                  Predicate<R> filter, long limit) {
        if (source == dest || limit <= 0) return 0;
        // Capture available stock once. Creative sources expose a per-cycle allowance that never depletes.
        long available = 0;
        for (int i = 0; i < source.size() && available < limit; i++) {
            available += Math.min(limit - available, source.getAmountAsLong(i));
        }
        if (available == 0) return 0;
        if (available > Integer.MAX_VALUE && source instanceof BulkResourceHandler<R> bulk) {
            return moveBulk(bulk, dest, filter, available);
        }
        // With a native source, stop as soon as the destination accepts less than a batch.
        long moved = 0;
        try (var transaction = Transaction.openRoot()) {
            while (moved < available) {
                int batch = (int) Math.min(Integer.MAX_VALUE, available - moved);
                int transferred = ResourceHandlerUtil.moveStacking(source, dest, filter, batch, transaction);
                moved += transferred;
                if (transferred < batch) break;
            }
            transaction.commit();
        }
        return moved;
    }

    private static <R extends Resource> long moveBulk(BulkResourceHandler<R> source, ResourceHandler<R> dest,
                                                      Predicate<R> filter, long available) {
        long moved = 0;
        try (var transaction = Transaction.openRoot()) {
            for (int i = 0; i < source.size() && moved < available; i++) {
                R resource = source.getResource(i);
                if (resource.isEmpty() || !filter.test(resource)) continue;
                long requested = Math.min(available - moved, source.getAmountAsLong(i));
                long offered;
                try (var simulation = Transaction.open(transaction)) {
                    offered = source.extract(i, resource, requested, simulation);
                }
                if (offered == 0) continue;
                try (var transfer = Transaction.open(transaction)) {
                    long inserted = insertStacking(dest, resource, offered, transfer);
                    // An exact-amount source may reject a smaller extraction after partial acceptance.
                    if (inserted == 0 || source.extract(i, resource, inserted, transfer) != inserted) continue;
                    moved += inserted;
                    transfer.commit();
                }
            }
            transaction.commit();
        }
        return moved;
    }

    /** Fills occupied slots before empty slots, following NeoForge's stacking order for larger batches. */
    public static <R extends Resource> long insertStacking(ResourceHandler<R> target, R resource, long amount,
                                                          TransactionContext transaction) {
        if (amount <= Integer.MAX_VALUE) {
            return ResourceHandlerUtil.insertStacking(target, resource, (int) amount, transaction);
        }
        long inserted = 0;
        for (int pass = 0; pass < 2 && inserted < amount; pass++) {
            for (int i = 0; i < target.size() && inserted < amount; i++) {
                if (target.getResource(i).isEmpty() != (pass == 1)) continue;
                inserted += insert(target, i, resource, amount - inserted, transaction);
            }
        }
        return inserted;
    }

    /** Offers a batch to the handler, retaining its own distribution rules. */
    public static <R extends Resource> long insert(ResourceHandler<R> target, R resource, long amount,
                                                  TransactionContext transaction) {
        if (amount > Integer.MAX_VALUE && target instanceof BulkResourceHandler<R> bulk) {
            return bulk.insert(resource, amount, transaction);
        }
        long inserted = 0;
        while (inserted < amount) {
            int batch = (int) Math.min(Integer.MAX_VALUE, amount - inserted);
            int actual = target.insert(resource, batch, transaction);
            inserted += actual;
            if (actual < batch) break;
        }
        return inserted;
    }

    /** Insert up to the requested amount into one slot in the caller's transaction. */
    public static <R extends Resource> long insert(ResourceHandler<R> target, int index, R resource, long amount,
                                                  TransactionContext transaction) {
        if (amount > Integer.MAX_VALUE && target instanceof BulkResourceHandler<R> bulk) {
            return bulk.insert(index, resource, amount, transaction);
        }
        long inserted = 0;
        while (inserted < amount) {
            int batch = (int) Math.min(Integer.MAX_VALUE, amount - inserted);
            int actual = target.insert(index, resource, batch, transaction);
            inserted += actual;
            if (actual < batch) break;
        }
        return inserted;
    }

    /** Removes a matching resource across slots, stopping when the requested count has been reached. */
    public static <R extends Resource> long extract(ResourceHandler<R> source, R resource, long amount,
                                                    TransactionContext transaction) {
        if (amount <= Integer.MAX_VALUE) return source.extract(resource, (int) amount, transaction);
        long extracted = 0;
        for (int i = 0; i < source.size() && extracted < amount; i++) {
            if (source.getResource(i).equals(resource)) {
                extracted += extract(source, i, resource, amount - extracted, transaction);
            }
        }
        return extracted;
    }

    /** Extract up to the requested amount from one slot in the caller's transaction. */
    public static <R extends Resource> long extract(ResourceHandler<R> source, int index, R resource, long amount,
                                                    TransactionContext transaction) {
        if (amount > Integer.MAX_VALUE && source instanceof BulkResourceHandler<R> bulk) {
            return bulk.extract(index, resource, amount, transaction);
        }
        long extracted = 0;
        while (extracted < amount) {
            int batch = (int) Math.min(Integer.MAX_VALUE, amount - extracted);
            int actual = source.extract(index, resource, batch, transaction);
            extracted += actual;
            if (actual < batch) break;
        }
        return extracted;
    }

    /** Commits the entire batch only if every drop fits, including collisions between different drops. */
    public static boolean addItemsToItemHandler(ResourceHandler<ItemResource> handler, List<ItemStack> items) {
        try (var transaction = Transaction.openRoot()) {
            for (var stack : items) {
                if (stack.isEmpty()) continue;
                int inserted = ResourceHandlerUtil.insertStacking(handler, ItemResource.of(stack), stack.getCount(), transaction);
                if (inserted != stack.getCount()) return false;
            }
            transaction.commit();
            return true;
        }
    }

    public static boolean extractItemsFromPlayerInv(Player player, List<ItemStack> items, boolean simulate) {
        var inventory = player.getInventory();

        for (var stack : items) {
            var found = ContainerHelper.clearOrCountMatchingItems(inventory, (s) -> s.is(stack.getItem()),
                    stack.getCount(), simulate);
            if (found < stack.getCount()) return false;
        }

        if (!simulate) player.inventoryMenu.broadcastChanges();
        return true;
    }
}
