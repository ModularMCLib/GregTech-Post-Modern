package com.modularmc.gtpm.common.blockentity;

import com.modularmc.gtpm.api.blockentity.PipeBlockEntity;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.data.chemical.material.properties.ItemPipeProperties;
import com.modularmc.gtpm.common.block.ItemPipeBlock;
import com.modularmc.gtpm.common.pipelike.item.ItemNetHandler;
import com.modularmc.gtpm.common.pipelike.item.ItemPipeNet;
import com.modularmc.gtpm.common.pipelike.item.ItemPipeType;
import com.modularmc.gtpm.utils.FacingPos;
import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.EnumMap;

public class ItemPipeBlockEntity extends PipeBlockEntity<ItemPipeType, ItemPipeProperties> {

    protected WeakReference<ItemPipeNet> currentItemPipeNet = new WeakReference<>(null);

    @Getter
    private final EnumMap<Direction, ItemNetHandler> handlers = new EnumMap<>(Direction.class);
    @Getter
    private final Object2IntMap<FacingPos> transferred = new Object2IntOpenHashMap<>();
    @Getter
    private ItemNetHandler defaultHandler;
    // the ItemNetHandler can only be created on the server so we have a empty placeholder for the client
    private final ResourceHandler<ItemResource> clientCapability = EmptyResourceHandler.instance();

    private int transferredItems;
    private final SnapshotJournal<Integer> throughput = new SnapshotJournal<>() {

        @Override
        protected Integer createSnapshot() {
            return transferredItems;
        }

        @Override
        protected void revertToSnapshot(Integer previous) {
            transferredItems = previous;
        }
    };
    private final SnapshotJournal<Object2IntMap<FacingPos>> distribution = new SnapshotJournal<>() {

        @Override
        protected Object2IntMap<FacingPos> createSnapshot() {
            return new Object2IntOpenHashMap<>(transferred);
        }

        @Override
        protected void revertToSnapshot(Object2IntMap<FacingPos> previous) {
            transferred.clear();
            transferred.putAll(previous);
        }
    };
    private long windowStart;
    private long unusedWindows;

    public ItemPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public long getLevelTime() {
        return hasLevel() ? getLevel().getGameTime() : 0L;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        windowStart = getLevelTime();
        unusedWindows = 0;
        transferredItems = 0;
    }

    public void ensureHandlersInitialized() {
        if (getHandlers().isEmpty())
            initHandlers();
    }

    public void initHandlers() {
        ItemPipeNet net = getItemPipeNet();
        if (net == null) {
            return;
        }
        for (Direction facing : GTUtil.DIRECTIONS) {
            handlers.put(facing, new ItemNetHandler(net, this, facing));
        }
        defaultHandler = new ItemNetHandler(net, this, null);
    }

    public void checkNetwork() {
        if (defaultHandler != null) {
            ItemPipeNet current = getItemPipeNet();
            if (defaultHandler.getNetwork() != current) {
                defaultHandler.setNetwork(current);
                for (ItemNetHandler handler : handlers.values()) {
                    handler.setNetwork(current);
                }
            }
        }
    }

    @Override
    public boolean canAttachTo(Direction side) {
        if (level == null) return false;
        if (level.getBlockEntity(getBlockPos().relative(side)) instanceof ItemPipeBlockEntity) {
            return false;
        }
        return GTTransferUtils.hasAdjacentItemHandler(level, getBlockPos(), side);
    }

    @Nullable
    public ItemPipeNet getItemPipeNet() {
        if (level instanceof ServerLevel serverLevel &&
                getBlockState().getBlock() instanceof ItemPipeBlock itemPipeBlock) {
            ItemPipeNet currentItemPipeNet = this.currentItemPipeNet.get();
            if (currentItemPipeNet != null && currentItemPipeNet.isValid() &&
                    currentItemPipeNet.containsNode(getBlockPos()))
                return currentItemPipeNet; // return current net if it is still valid
            currentItemPipeNet = itemPipeBlock.getWorldPipeNet(serverLevel).getNetFromPos(getBlockPos());
            if (currentItemPipeNet != null) {
                this.currentItemPipeNet = new WeakReference<>(currentItemPipeNet);
            }
        }
        return this.currentItemPipeNet.get();
    }

    public void resetTransferred() {
        transferred.clear();
    }

    // Advance by elapsed windows, independently of how often a route is probed or rolled back.
    private void updateTransferredState() {
        long now = getLevelTime();
        long elapsed = now - windowStart;
        if (elapsed < 0) {
            windowStart = now;
            unusedWindows = 0;
            transferredItems = 0;
        } else if (elapsed >= 20) {
            long windows = elapsed / 20;
            unusedWindows = transferredItems == 0 ? unusedWindows + windows : windows - 1;
            windowStart += windows * 20;
            transferredItems = 0;
        }
    }

    /** Only an indivisible batch can use idle windows, and only before this window has been charged. */
    public int getTransferAllowance(int limit, boolean exact) {
        int used = getTransferredItems();
        if (exact && used == 0) return (int) Math.min(Integer.MAX_VALUE, (unusedWindows + 1) * limit);
        return limit - used;
    }

    public void addTransferredItems(int amount, TransactionContext transaction) {
        updateTransferredState();
        throughput.updateSnapshots(transaction);
        transferredItems += amount;
    }

    public void recordDistribution(FacingPos target, int amount, int baseline, TransactionContext transaction) {
        distribution.updateSnapshots(transaction);
        if (baseline > 0) {
            for (var entry : transferred.object2IntEntrySet()) {
                entry.setValue(Math.max(0, entry.getIntValue() - baseline));
            }
        }
        transferred.mergeInt(target, amount, Integer::sum);
    }

    public int getTransferredItems() {
        updateTransferredState();
        return this.transferredItems;
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.handlers.clear();
    }

    public ResourceHandler<ItemResource> getHandler(@Nullable Direction side, boolean useCoverCapability) {
        ensureHandlersInitialized();
        checkNetwork();
        if (this.currentItemPipeNet.get() == null) return null;

        ItemNetHandler handler = getHandlers().getOrDefault(side, getDefaultHandler());
        if (!useCoverCapability || side == null) return handler;

        CoverBehavior cover = getCoverContainer().getCoverAtSide(side);
        return cover != null ? cover.getItemHandlerCap(handler) : handler;
    }
}
