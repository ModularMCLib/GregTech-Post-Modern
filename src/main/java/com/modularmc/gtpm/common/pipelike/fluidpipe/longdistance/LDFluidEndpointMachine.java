package com.modularmc.gtpm.common.pipelike.fluidpipe.longdistance;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.transfer.SidedResourceHandler;
import com.modularmc.gtpm.common.machine.storage.LongDistanceEndpointMachine;
import com.modularmc.gtpm.utils.GTTransferUtils;

import java.util.List;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import org.jetbrains.annotations.Nullable;

public class LDFluidEndpointMachine extends LongDistanceEndpointMachine {

    public LDFluidEndpointMachine(BlockEntityCreationInfo info) {
        super(info, LDFluidPipeType.INSTANCE);
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> getFluidHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        if (isRemote() || getIoType() != IO.IN || side != getFrontFacing()) {
            return null;
        }
        var endpoint = getLink();
        if (endpoint == null) {
            return null;
        }
        var target = GTTransferUtils.getAdjacentFluidHandler(getLevel(), endpoint.getBlockPos(), endpoint.getOutputFacing());
        return target.isEmpty() ? null : new SidedResourceHandler<>(List.of(target.get()), IO.IN,
                resource -> true, resource -> false);
    }
}
