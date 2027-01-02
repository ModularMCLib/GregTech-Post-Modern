package com.modularmc.gtpm.api.misc.forge;

import com.modularmc.gtpm.api.capability.IThermalFluidHandlerItemStack;

import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import lombok.Getter;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ThermalFluidHandlerItemStack extends FilteredFluidHandlerItemStack
                                               implements IThermalFluidHandlerItemStack {

    @Getter
    private final int maxFluidTemperature;
    @Getter
    private final boolean gasProof;
    @Getter
    private final boolean acidProof;
    @Getter
    private final boolean cryoProof;
    @Getter
    private final boolean plasmaProof;

    public ThermalFluidHandlerItemStack(ItemAccess access, long capacity, int maxFluidTemperature,
                                        boolean gasProof, boolean acidProof, boolean cryoProof, boolean plasmaProof,
                                        boolean allowPartialFill) {
        super(access, capacity, allowPartialFill, fluid -> true);
        this.maxFluidTemperature = maxFluidTemperature;
        this.gasProof = gasProof;
        this.acidProof = acidProof;
        this.cryoProof = cryoProof;
        this.plasmaProof = plasmaProof;
    }

    @Override
    protected boolean accepts(FluidResource resource) {
        return resource.test(this::canFillFluidType);
    }
}
