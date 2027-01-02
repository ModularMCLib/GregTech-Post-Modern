package com.modularmc.gtpm.common.pipelike.item;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.common.blockentity.ItemPipeBlockEntity;
import com.modularmc.gtpm.common.cover.ConveyorCover;
import com.modularmc.gtpm.common.cover.ItemFilterCover;
import com.modularmc.gtpm.common.cover.RobotArmCover;
import com.modularmc.gtpm.common.cover.data.DistributionMode;
import com.modularmc.gtpm.common.cover.data.TransferMode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ItemNetHandler implements ResourceHandler<ItemResource> {

    @Getter
    @Setter
    private ItemPipeNet network;
    private final ItemPipeBlockEntity pipe;
    @Getter
    private final @Nullable Direction facing;
    public ItemNetHandler(ItemPipeNet net, ItemPipeBlockEntity pipe, @Nullable Direction facing) {
        this.network = net;
        this.pipe = pipe;
        this.facing = facing;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (amount == 0 || !isValid(index, resource)) return 0;
        CoverBehavior pipeCover = facing == null ? null : pipe.getCoverContainer().getCoverAtSide(facing);
        CoverBehavior tileCover = facing == null ? null : getCoverOnNeighbour(pipe.getBlockPos(), facing);
        if (pipeCover instanceof ConveyorCover && tileCover instanceof ConveyorCover) return 0;

        if (tileCover instanceof ItemFilterCover filter && filter.getFilterMode().filters(IO.OUT) &&
                !resource.test(filter.getItemFilter())) return 0;
        ConveyorCover conveyor = pipeCover instanceof ConveyorCover attached ? attached :
                tileCover instanceof ConveyorCover adjacent ? adjacent : null;
        var paths = network.getNetData(pipe.getBlockPos(), facing, ItemRoutePathSet.FULL);
        if (paths.isEmpty()) return 0;
        if (conveyor == null || conveyor.getDistributionMode() == DistributionMode.INSERT_FIRST) {
            int inserted = 0;
            for (var route : new ObjectArrayList<>(paths)) {
                inserted += insertIntoTarget(route, resource, amount - inserted, transaction, false);
                if (inserted == amount) break;
            }
            return inserted;
        }
        if (conveyor.getDistributionMode() == DistributionMode.ROUND_ROBIN_GLOBAL) {
            return distributeEqually(new ObjectArrayList<>(paths), resource, amount, transaction);
        }
        int inserted = distributeEqually(new ObjectArrayList<>(network.getNetData(pipe.getBlockPos(), facing,
                ItemRoutePathSet.NONRESTRICTED)), resource, amount, transaction);
        if (inserted == amount) return amount;
        return inserted + distributeEqually(new ObjectArrayList<>(network.getNetData(pipe.getBlockPos(), facing,
                ItemRoutePathSet.RESTRICTED)), resource, amount - inserted, transaction);
    }

    private int distributeEqually(List<ItemRoutePath> paths, ItemResource resource, int amount, TransactionContext transaction) {
        var transferred = new ObjectArrayList<EnhancedRoundRobinData>();
        IntList steps = new IntArrayList();
        int min = Integer.MAX_VALUE;
        for (ItemRoutePath inv : paths) {
            int ins;
            try (var probe = Transaction.open(transaction)) {
                ins = insertIntoTarget(inv, resource, amount, probe, true);
            }
            if (ins <= 0) continue;
            int didTransfer = pipe.getTransferred().getInt(inv.toFacingPos());
            EnhancedRoundRobinData data = new EnhancedRoundRobinData(inv, ins, didTransfer);
            transferred.add(data);

            min = Math.min(min, didTransfer);

            if (!steps.contains(didTransfer)) {
                steps.add(didTransfer);
            }
        }

        if (transferred.isEmpty()) return 0;
        transferred.sort(Comparator.comparingInt(data -> data.transferred));
        steps.sort(Integer::compare);

        int c = amount / transferred.size();
        int m = amount % transferred.size();
        List<EnhancedRoundRobinData> transferredCopy = new ObjectArrayList<>(transferred);
        int nextStep = steps.removeInt(0);

        // equally distribute items over all inventories
        // it takes into account how much was inserted in total
        // f.e. if inv1 has 2 inserted and inv2 has 6 inserted, it will first try to insert 4 into inv1 so that both
        // have 6 and then it will distribute the rest equally
        outer:
        while (amount > 0 && !transferredCopy.isEmpty()) {
            Iterator<EnhancedRoundRobinData> iterator = transferredCopy.iterator();
            while (iterator.hasNext()) {
                EnhancedRoundRobinData data = iterator.next();
                if (nextStep >= 0 && data.transferred >= nextStep)
                    break;

                int toInsert;
                if (nextStep <= 0) {
                    if (amount <= m) {
                        toInsert = 1;
                    } else {
                        toInsert = Math.min(c, amount);
                    }
                } else {
                    toInsert = Math.min(amount, nextStep - data.transferred);
                }
                toInsert = Math.min(toInsert, data.maxInsertable - data.toTransfer);
                data.toTransfer += toInsert;
                if (data.toTransfer == data.maxInsertable) iterator.remove();
                data.transferred += toInsert;

                if ((amount -= toInsert) == 0) {
                    break outer;
                }
            }

            for (EnhancedRoundRobinData data : transferredCopy) {
                if (data.transferred < nextStep)
                    continue outer;
            }
            if (transferredCopy.isEmpty()) break;
            if (steps.isEmpty()) {
                if (nextStep >= 0) {
                    c = amount / transferredCopy.size();
                    m = amount % transferredCopy.size();
                    nextStep = -1;
                }
            } else {
                nextStep = steps.removeInt(0);
            }
        }

        int inserted = 0;

        for (var data : transferred) {
            if (data.toTransfer == 0) continue;
            int actual = insertIntoTarget(data.routePath, resource, data.toTransfer, transaction, false);
            if (actual == 0) continue;
            pipe.recordDistribution(data.routePath.toFacingPos(), actual, inserted == 0 ? min : 0, transaction);
            inserted += actual;
        }
        return inserted;
    }

    private int insertIntoTarget(ItemRoutePath route, ItemResource resource, int amount,
                                 TransactionContext transaction, boolean estimateCapacity) {
        var targetPipe = route.getTargetPipe();
        var side = route.getTargetFacing();
        var pipeCover = targetPipe.getCoverContainer().getCoverAtSide(side);
        var tileCover = getCoverOnNeighbour(targetPipe.getBlockPos(), side);
        var arm = pipeCover instanceof RobotArmCover output && output.getIo() == IO.OUT ? output :
                tileCover instanceof RobotArmCover input && input.getIo() == IO.IN ? input : null;
        int allowance = amount;
        if (!estimateCapacity) {
            int limit = Math.round(route.getProperties().getTransferRate() * 64);
            boolean exact = arm != null && arm.getTransferMode() == TransferMode.TRANSFER_EXACT;
            allowance = Math.min(amount, pipe.getTransferAllowance(limit, exact));
        }
        if (allowance <= 0 || !route.matchesFilters(resource.toStack(amount))) return 0;

        if (pipeCover != null) {
            var offer = new ItemStacksResourceHandler(1);
            offer.set(0, resource, amount);
            var view = pipeCover.getItemHandlerCap(offer);
            if (view == null) return 0;
            if (view != offer) {
                try (var probe = Transaction.open(transaction)) {
                    allowance = view.extract(0, resource, allowance, probe);
                }
                if (allowance == 0) return 0;
            }
        }

        var handler = route.getHandler(network.getLevel());
        if (handler == null) return 0;
        int inserted = arm == null ? ResourceHandlerUtil.insertStacking(handler, resource, allowance, transaction) :
                arm.insertFromPipe(handler, resource, amount, allowance, transaction);
        if (!estimateCapacity && inserted > 0) pipe.addTransferredItems(inserted, transaction);
        return inserted;
    }

    private @Nullable CoverBehavior getCoverOnNeighbour(BlockPos pos, Direction handlerFacing) {
        var level = pipe.getLevel();
        if (level == null) return null;
        BlockEntity tile = pipe.getLevel().getBlockEntity(pos.relative(handlerFacing));
        if (tile == null) return null;

        ICoverable coverable = GTCapabilityHelper.getCoverable(pipe.getLevel(), pos.relative(handlerFacing),
                handlerFacing.getOpposite());
        if (coverable == null) return null;
        return coverable.getCoverAtSide(handlerFacing.getOpposite());
    }

    private static final class EnhancedRoundRobinData {

        private final ItemRoutePath routePath;
        private final int maxInsertable;
        private int transferred;
        private int toTransfer = 0;

        private EnhancedRoundRobinData(ItemRoutePath routePath, int maxInsertable, int transferred) {
            this.maxInsertable = maxInsertable;
            this.transferred = transferred;
            this.routePath = routePath;
        }
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return resource.isEmpty() ? 64 : resource.getMaxStackSize();
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return network != null && !pipe.isRemoved() && (facing == null || !pipe.isBlocked(facing));
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        // Pipes route offers directly to the destination and never hold extractable inventory.
        return 0;
    }
}
