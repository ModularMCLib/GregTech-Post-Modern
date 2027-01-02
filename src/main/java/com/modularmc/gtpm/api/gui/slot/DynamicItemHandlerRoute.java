package com.modularmc.gtpm.api.gui.slot;

import com.modularmc.gtpm.GTPM;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Routes a fixed logical slot range to the current item handler of one target identity.
 *
 * <p>
 * The target is resolved for every operation. This keeps a menu slot attached to its UUID without retaining a
 * machine-owned group, handler, or mutable list index across lifecycle changes.
 * </p>
 */
@NullMarked
public final class DynamicItemHandlerRoute implements ResourceHandler<ItemResource> {

    @Getter
    private final UUID targetId;
    @Getter
    private final UUID targetIncarnation;
    private final int logicalSlotCount;
    private final BiFunction<UUID, UUID, @Nullable ResourceHandler<ItemResource>> handlerResolver;
    private boolean reportedInvalidShape;

    /**
     * Creates a route whose logical shape remains stable while its target handler may be replaced.
     *
     * @param targetId          stable business identity resolved for every inventory operation
     * @param targetIncarnation identity of the routed logical target lifecycle
     * @param logicalSlotCount  fixed slot count exposed to the menu
     * @param handlerResolver   resolver returning the matching lifecycle's current handler, or {@code null} when absent
     */
    public DynamicItemHandlerRoute(UUID targetId, UUID targetIncarnation, int logicalSlotCount,
                                   BiFunction<UUID, UUID, @Nullable ResourceHandler<ItemResource>> handlerResolver) {
        this.targetId = targetId;
        this.targetIncarnation = targetIncarnation;
        this.logicalSlotCount = logicalSlotCount;
        this.handlerResolver = handlerResolver;
    }

    @Override
    public int size() {
        return logicalSlotCount;
    }

    @Override
    public ItemResource getResource(int index) {
        var handler = resolveCurrentHandler();
        return handler == null ? ItemResource.EMPTY : handler.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        var handler = resolveCurrentHandler();
        return handler == null ? 0 : handler.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        var handler = resolveCurrentHandler();
        return handler == null ? 0 : handler.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        var handler = resolveCurrentHandler();
        return handler != null && handler.isValid(index, resource);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        var handler = resolveCurrentHandler();
        if (handler != null) return handler.insert(index, resource, amount, transaction);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        var handler = resolveCurrentHandler();
        if (handler != null) return handler.extract(index, resource, amount, transaction);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0;
    }

    /** Protocol preparation checks the current identity and slot count without retaining the resolved handler. */
    public boolean isResolved() {
        return resolveCurrentHandler() != null;
    }

    private @Nullable ResourceHandler<ItemResource> resolveCurrentHandler() {
        var handler = handlerResolver.apply(targetId, targetIncarnation);
        if (handler != null && !hasRequiredSlots(handler)) return null;
        reportedInvalidShape = false;
        return handler;
    }

    private boolean hasRequiredSlots(ResourceHandler<ItemResource> handler) {
        int resolvedSlotCount = handler.size();
        if (resolvedSlotCount < logicalSlotCount) {
            if (!reportedInvalidShape) {
                GTPM.LOGGER.error("Dynamic item handler target {} resolved {} slots but its route requires {}",
                        targetId, resolvedSlotCount, logicalSlotCount);
                reportedInvalidShape = true;
            }
            return false;
        }
        return true;
    }
}
