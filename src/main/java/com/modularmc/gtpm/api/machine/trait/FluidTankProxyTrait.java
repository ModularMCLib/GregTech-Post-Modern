package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

public class FluidTankProxyTrait extends MachineTrait
                                 implements ICapabilityTrait.Fluids {

    public static final MachineTraitType<FluidTankProxyTrait> TYPE = new MachineTraitType<>(FluidTankProxyTrait.class);

    @Override
    public MachineTraitType<FluidTankProxyTrait> getTraitType() {
        return TYPE;
    }

    @Getter
    public final IO capabilityIO;
    private ResourceHandler<FluidResource> proxy = EmptyResourceHandler.instance();

    public FluidTankProxyTrait(IO capabilityIO) {
        this.capabilityIO = capabilityIO;
    }

    public void setProxy(@Nullable ResourceHandler<FluidResource> handler) {
        proxy = handler == null ? EmptyResourceHandler.instance() : handler;
        getMachine().invalidateCapabilities();
    }

    @Override
    public int size() {
        return proxy.size();
    }

    @Override
    public FluidResource getResource(int index) {
        return proxy.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return proxy.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return proxy.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return proxy.isValid(index, resource);
    }

    @Override
    public long insert(int index, FluidResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? GTTransferUtils.insert(proxy, index, resource, amount, transaction) : 0;
    }

    @Override
    public long insert(FluidResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? GTTransferUtils.insert(proxy, resource, amount, transaction) : 0;
    }

    @Override
    public long extract(int index, FluidResource resource, long amount, TransactionContext transaction) {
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
            var filter = getMachine().getFluidCapFilter(facing, IO.OUT);
            GTTransferUtils.getAdjacentFluidHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferFluidsFiltered(this, adj, filter));
        }
    }
}
