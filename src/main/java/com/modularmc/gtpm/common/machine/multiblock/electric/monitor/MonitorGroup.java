package com.modularmc.gtpm.common.machine.multiblock.electric.monitor;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.capability.IMonitorComponent;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.component.IItemComponent;
import com.modularmc.gtpm.api.item.component.IMonitorModuleItem;
import com.modularmc.gtpm.api.placeholder.PlaceholderContext;
import com.modularmc.gtpm.api.sync_system.SyncDataHolder;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.datacomponents.TextLineList;
import com.modularmc.gtpm.utils.GlobalPosWithRot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.UnaryOperator;

public class MonitorGroup implements ISyncManaged {

    @Getter
    @SaveField
    @SyncToClient
    private UUID identity;
    @Getter
    @SaveField
    @SyncToClient
    private UUID dynamicItemSlotIncarnation;
    @Getter
    @SaveField
    @SyncToClient
    private UUID moduleSlotIncarnation;
    @Getter
    @SaveField
    @SyncToClient
    private long textConfigurationRevision;
    @Getter
    @SaveField
    @SyncToClient
    private final Set<BlockPos> monitorPositions = new HashSet<>();
    @Getter
    @SaveField
    @SyncToClient
    private String name;
    @Getter
    @SaveField
    @SyncToClient
    private final CustomItemStackHandler itemStackHandler;
    @Getter
    @SaveField
    @SyncToClient
    private final CustomItemStackHandler placeholderSlotsHandler;
    @SaveField
    @SyncToClient
    @Setter
    private @Nullable BlockPos target;
    @SaveField
    @SyncToClient
    @Getter
    @Setter
    private @Nullable Direction targetCoverSide;
    @SaveField
    @SyncToClient
    @Getter
    @Setter
    private int dataSlot = 0;

    // A viewer who cannot see the target can still refer to this exact binding when unlinking it.
    private UUID targetBinding = UUID.randomUUID();
    @Getter
    @SyncToClient
    private @Nullable UUID hiddenTarget;

    private SyncDataHolder syncDataHolder;

    public MonitorGroup() {
        this("");
    }

    @Override
    public SyncDataHolder getSyncDataHolder() {
        if (syncDataHolder == null) syncDataHolder = new SyncDataHolder(this);
        return syncDataHolder;
    }

    @Override
    public ISyncManaged getParentSyncObject() {
        return null;
    }

    public static boolean isModule(ItemStack stack) {
        if (stack.getItem() instanceof IComponentItem componentItem) {
            for (IItemComponent itemComponent : componentItem.getComponents()) {
                if (itemComponent instanceof IMonitorModuleItem) return true;
            }
        }
        return false;
    }

    public static CustomItemStackHandler createModuleHandler() {
        CustomItemStackHandler customItemStackHandler = new CustomItemStackHandler(1);
        customItemStackHandler.setFilter(MonitorGroup::isModule);
        return customItemStackHandler;
    }

    /** Creates the fixed placeholder inventory used by new and codec-restored groups. */
    public static CustomItemStackHandler createPlaceholderHandler() {
        return new CustomItemStackHandler(CentralMonitorGroupItemHandler.PLACEHOLDER_SLOT_COUNT);
    }

    public MonitorGroup(String name) {
        this(name, createModuleHandler(), createPlaceholderHandler());
    }

    public MonitorGroup(String name, CustomItemStackHandler handler, CustomItemStackHandler placeholderSlotsHandler) {
        this(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, name, handler, placeholderSlotsHandler);
    }

    private MonitorGroup(UUID identity, UUID dynamicItemSlotIncarnation, UUID moduleSlotIncarnation,
                         long textConfigurationRevision,
                         String name, CustomItemStackHandler handler,
                         CustomItemStackHandler placeholderSlotsHandler) {
        this.identity = identity;
        this.dynamicItemSlotIncarnation = dynamicItemSlotIncarnation;
        this.moduleSlotIncarnation = moduleSlotIncarnation;
        setTextConfigurationRevision(textConfigurationRevision);
        this.name = name;
        this.itemStackHandler = handler;
        this.itemStackHandler.setFilter(MonitorGroup::isModule);
        this.placeholderSlotsHandler = placeholderSlotsHandler;
    }

    /**
     * Restores a group with the stable identities carried by saved or synchronized data.
     */
    public static MonitorGroup restore(UUID identity, UUID dynamicItemSlotIncarnation, UUID moduleSlotIncarnation,
                                       String name,
                                       CustomItemStackHandler handler,
                                       CustomItemStackHandler placeholderSlotsHandler) {
        return restore(identity, dynamicItemSlotIncarnation, moduleSlotIncarnation, 0, name, handler,
                placeholderSlotsHandler);
    }

    /**
     * Restores a group with its stable identities and text configuration revision.
     */
    public static MonitorGroup restore(UUID identity, UUID dynamicItemSlotIncarnation, UUID moduleSlotIncarnation,
                                       long textConfigurationRevision,
                                       String name,
                                       CustomItemStackHandler handler,
                                       CustomItemStackHandler placeholderSlotsHandler) {
        return new MonitorGroup(identity, dynamicItemSlotIncarnation, moduleSlotIncarnation,
                textConfigurationRevision, name, handler, placeholderSlotsHandler);
    }

    /**
     * Creates a new empty group with an identity already validated by the owning Central Monitor.
     */
    public static MonitorGroup createWithIdentity(UUID identity, String name) {
        return new MonitorGroup(identity, UUID.randomUUID(), UUID.randomUUID(), 0, name, createModuleHandler(),
                createPlaceholderHandler());
    }

    /**
     * Invalidates actions opened for the previous physical module-slot occupant.
     */
    public void rotateModuleSlotIncarnation() {
        moduleSlotIncarnation = UUID.randomUUID();
        textConfigurationRevision = 0;
    }

    /**
     * Restores the authoritative revision carried by save data or server synchronization.
     */
    public void setTextConfigurationRevision(long revision) {
        if (revision < 0) {
            throw new IllegalArgumentException("Monitor group text configuration revision must be non-negative");
        }
        textConfigurationRevision = revision;
    }

    /**
     * Applies one validated text configuration without replacing the physical module-slot occupant.
     */
    public void applyTextConfiguration(TextLineList configuration) {
        long nextRevision = Math.incrementExact(textConfigurationRevision);
        var module = ItemUtil.getStack(itemStackHandler, 0);
        module.set(GTDataComponents.FORMAT_STRING_LIST, configuration);
        module.update(GTDataComponents.TEXT_LINE_LIST, TextLineList.EMPTY, lines -> lines.withScale(configuration.scale()));
        itemStackHandler.setComponents(0, module.getComponentsPatch());
        textConfigurationRevision = nextRevision;
    }

    /**
     * Atomically replaces the raw target configuration and invalidates the cover side derived from its old target.
     */
    public void setTargetAndDataSlot(@Nullable BlockPos target, int dataSlot) {
        this.target = target;
        this.dataSlot = dataSlot;
        this.targetCoverSide = null;
        targetBinding = UUID.randomUUID();
    }

    public MonitorGroup withoutTarget() {
        var group = new MonitorGroup(identity, dynamicItemSlotIncarnation, moduleSlotIncarnation,
                textConfigurationRevision, name, createModuleHandler(), createPlaceholderHandler());
        group.monitorPositions.addAll(monitorPositions);
        group.hiddenTarget = targetBinding;
        return group;
    }

    public boolean matchesHiddenTarget(UUID binding) {
        return target != null && targetBinding.equals(binding);
    }

    public void add(BlockPos pos) {
        monitorPositions.add(pos);
    }

    public void remove(BlockPos pos) {
        monitorPositions.remove(pos);
    }

    public List<BlockPos> getRow(int row, UnaryOperator<BlockPos> toRelative) throws IndexOutOfBoundsException {
        IntSet yLevelsSet = new IntOpenHashSet();
        for (BlockPos pos : monitorPositions) {
            yLevelsSet.add(toRelative.apply(pos).getY());
        }
        if (row < 0) row += yLevelsSet.size();
        int y = yLevelsSet.intStream().sorted().toArray()[row];
        List<BlockPos> rowPositions = new ArrayList<>();
        for (BlockPos pos : monitorPositions) {
            if (toRelative.apply(pos).getY() == y) {
                rowPositions.add(toRelative.apply(pos));
            }
        }
        rowPositions.sort(Comparator.comparingInt(Vec3i::getX));
        return rowPositions;
    }

    public boolean contains(BlockPos pos) {
        return monitorPositions.contains(pos);
    }

    public boolean isEmpty() {
        return monitorPositions.isEmpty();
    }

    public @Nullable CoverBehavior getTargetCover(Level level) {
        PlaceholderContext context = resolvePlaceholderContext(level, identity);
        return context == null ? null : context.cover();
    }

    public @Nullable BlockPos getTargetRaw() {
        return target;
    }

    public @Nullable BlockPos getTarget(Level level) {
        PlaceholderContext context = resolvePlaceholderContext(level, identity);
        if (context == null) return null;
        setTargetCoverSide(context.side());
        return context.pos();
    }

    public Level getTargetLevel(Level level) {
        PlaceholderContext context = resolvePlaceholderContext(level, identity);
        return context == null ? level : context.level();
    }

    public @Nullable ResourceHandler<ItemResource> getTargetDataItems(Level monitorLevel) {
        BlockPos pos = target;
        if (pos == null || !monitorLevel.isLoaded(pos)) return null;
        return getDataItemsAt(monitorLevel, pos);
    }

    private static @Nullable ResourceHandler<ItemResource> getDataItemsAt(Level level, BlockPos pos) {
        IMonitorComponent component = GTCapabilityHelper.getMonitorComponent(level, pos, null);
        return component == null ? null : component.getDataItems();
    }

    /**
     * Resolves a loaded target in the monitor's level or through its selected data hatch slot.
     * The caller can skip evaluation while the target or its level is unavailable.
     */
    public @Nullable PlaceholderContext resolvePlaceholderContext(Level monitorLevel, UUID uuid) {
        BlockPos pos = target;
        if (pos == null || !monitorLevel.isLoaded(pos)) return null;

        Level targetLevel = monitorLevel;
        Direction side = targetCoverSide;
        ResourceHandler<ItemResource> dataItems = getDataItemsAt(monitorLevel, pos);
        if (dataItems != null) {
            if (dataSlot < 0 || dataSlot >= dataItems.size()) return null;
            GlobalPosWithRot link = ItemUtil.getStack(dataItems, dataSlot).get(GTDataComponents.MONITOR_TARGET);
            if (link == null) return null;
            if (!link.dimension().equals(monitorLevel.dimension())) {
                MinecraftServer server = monitorLevel.getServer();
                if (server == null) return null;
                targetLevel = server.getLevel(link.dimension());
                if (targetLevel == null) return null;
            }
            pos = link.pos();
            if (!targetLevel.isLoaded(pos)) return null;
            side = link.side();
        }

        CoverBehavior cover = null;
        if (side != null) {
            ICoverable coverable = GTCapabilityHelper.getCoverable(targetLevel, pos, side);
            if (coverable != null) cover = coverable.getCoverAtSide(side);
        }
        return new PlaceholderContext(targetLevel, pos, side, placeholderSlotsHandler, cover, null, uuid, 0,
                monitorLevel, this);
    }
}
