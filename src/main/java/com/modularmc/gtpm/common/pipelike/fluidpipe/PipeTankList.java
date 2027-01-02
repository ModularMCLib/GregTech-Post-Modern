package com.modularmc.gtpm.common.pipelike.fluidpipe;

import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;
import com.modularmc.gtpm.common.blockentity.FluidPipeBlockEntity;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jspecify.annotations.Nullable;

public final class PipeTankList extends CombinedResourceHandler<FluidResource> {

    private final FluidPipeBlockEntity pipe;
    private final @Nullable Direction facing;
    private final RootCommitJournal[] receipts;

    public PipeTankList(FluidPipeBlockEntity pipe, @Nullable Direction facing, CustomFluidTank... tanks) {
        super(tanks);
        this.pipe = pipe;
        this.facing = facing;
        this.receipts = new RootCommitJournal[tanks.length];
        for (int i = 0; i < tanks.length; i++) {
            var tank = tanks[i];
            receipts[i] = new RootCommitJournal(() -> received(tank));
        }
    }

    private void received(CustomFluidTank tank) {
        pipe.receivedFrom(facing);
        if (!tank.isEmpty()) pipe.checkAndDestroy(tank);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        if (facing != null && pipe.isBlocked(facing)) return false;
        if (resource.isEmpty()) return true;
        int existing = ResourceHandlerUtil.indexOf(this, resource);
        return (existing < 0 || existing == index) && super.isValid(index, resource);
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (!isValid(index, resource)) return 0;
        int inserted = super.insert(index, resource, amount, transaction);
        if (inserted > 0) receipts[index].updateSnapshots(transaction);
        return inserted;
    }

    @Override
    public int insert(FluidResource resource, int amount, TransactionContext transaction) {
        int channel = ResourceHandlerUtil.indexOf(this, resource);
        if (channel >= 0) return insert(channel, resource, amount, transaction);
        for (int i = 0; i < size(); i++) {
            if (getResource(i).isEmpty()) return insert(i, resource, amount, transaction);
        }
        return 0;
    }
}
