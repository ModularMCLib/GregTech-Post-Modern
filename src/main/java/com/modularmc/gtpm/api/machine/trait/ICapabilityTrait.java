package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.transfer.BulkResourceHandler;

import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** A machine exposes these operations through its sided capability on the owning level thread. */
public interface ICapabilityTrait {

    /** Identifies an item inventory when assembling the machine's typed resource handlers. */
    interface Items extends ICapabilityTrait, BulkResourceHandler<ItemResource> {}

    /** Identifies a fluid inventory independently of the erased resource handler type. */
    interface Fluids extends ICapabilityTrait, BulkResourceHandler<FluidResource> {}

    /** Returns the directions allowed by this trait before covers and team permissions are applied. */
    IO getCapabilityIO();

    default boolean canCapInput() {
        return getCapabilityIO().support(IO.IN);
    }

    default boolean canCapOutput() {
        return getCapabilityIO().support(IO.OUT);
    }
}
