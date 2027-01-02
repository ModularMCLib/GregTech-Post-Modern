package com.modularmc.gtpm.api.misc.forge;

import com.modularmc.gtpm.api.item.datacomponents.LargeFluidContent;

import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import org.jspecify.annotations.NullMarked;

/** All quantum and super tanks use the machine's long component, including the lower tiers. */
@NullMarked
public final class QuantumFluidHandlerItemStack extends FilteredFluidHandlerItemStack {

    private final DataComponentType<LargeFluidContent> component;

    public QuantumFluidHandlerItemStack(ItemAccess access, DataComponentType<LargeFluidContent> component, long capacity) {
        super(access, capacity, true, fluid -> true);
        this.component = component;
    }

    @Override
    protected DataComponentType<LargeFluidContent> largeComponent() {
        return component;
    }
}
