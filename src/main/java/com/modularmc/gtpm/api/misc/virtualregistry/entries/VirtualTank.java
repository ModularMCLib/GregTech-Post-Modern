package com.modularmc.gtpm.api.misc.virtualregistry.entries;

import com.modularmc.gtpm.api.misc.virtualregistry.EntryTypes;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEntry;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;

import lombok.Getter;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class VirtualTank extends VirtualEntry {

    public static final int DEFAULT_CAPACITY = 160_000; // 160B for per second transfer
    @Getter
    @SaveField
    @SyncToClient
    private final CustomFluidTank fluidTank;
    @SaveField
    @SyncToClient
    private long capacity;

    public VirtualTank(long capacity) {
        this.capacity = capacity;
        fluidTank = new CustomFluidTank(capacity) {

            @Override
            protected long getCapacity(int index, FluidResource resource) {
                return VirtualTank.this.capacity;
            }
        };
    }

    public VirtualTank() {
        this(DEFAULT_CAPACITY);
    }

    @Override
    public EntryTypes<VirtualTank> getType() {
        return EntryTypes.ENDER_FLUID;
    }

    public void setFluid(FluidStack fluid) {
        fluidTank.set(fluid);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof VirtualTank other)) return false;
        return this.fluidTank == other.fluidTank;
    }

    @Override
    public void copyFrom(VirtualEntry source) {
        super.copyFrom(source);
        VirtualTank tank = (VirtualTank) source;
        this.capacity = tank.capacity;
        fluidTank.set(0, tank.fluidTank.getResource(0), tank.fluidTank.getAmountAsLong(0));
    }

    @Override
    public boolean canRemove() {
        return super.canRemove() && this.fluidTank.isEmpty();
    }
}
