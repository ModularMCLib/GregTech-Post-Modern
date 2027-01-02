package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ItemHandlerProxyTrait extends MachineTrait
                                   implements ICapabilityTrait.Items {

    public static final MachineTraitType<ItemHandlerProxyTrait> TYPE = new MachineTraitType<>(
            ItemHandlerProxyTrait.class);

    @Override
    public MachineTraitType<ItemHandlerProxyTrait> getTraitType() {
        return TYPE;
    }

    @Getter
    public final IO capabilityIO;
    private ResourceHandler<ItemResource> proxy = EmptyResourceHandler.instance();

    public ItemHandlerProxyTrait(IO capabilityIO) {
        this.capabilityIO = capabilityIO;
    }

    public void setProxy(@Nullable ResourceHandler<ItemResource> handler) {
        proxy = handler == null ? EmptyResourceHandler.instance() : handler;
        getMachine().invalidateCapabilities();
    }

    @Override
    public int size() {
        return proxy.size();
    }

    @Override
    public ItemResource getResource(int index) {
        return proxy.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return proxy.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return proxy.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return proxy.isValid(index, resource);
    }

    @Override
    public long insert(int index, ItemResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? GTTransferUtils.insert(proxy, index, resource, amount, transaction) : 0;
    }

    @Override
    public long insert(ItemResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? GTTransferUtils.insert(proxy, resource, amount, transaction) : 0;
    }

    @Override
    public long extract(int index, ItemResource resource, long amount, TransactionContext transaction) {
        return canCapOutput() ? GTTransferUtils.extract(proxy, index, resource, amount, transaction) : 0;
    }

    public boolean isEmpty() {
        return ResourceHandlerUtil.isEmpty(proxy);
    }

    public void exportToNearby(Direction... facings) {
        if (isEmpty()) return;
        var level = getMachine().getLevel();
        var pos = getMachine().getBlockPos();
        for (Direction facing : facings) {
            var filter = getMachine().getItemCapFilter(facing, IO.OUT);
            GTTransferUtils.getAdjacentItemHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferItemsFiltered(this, adj, filter));
        }
    }
}
