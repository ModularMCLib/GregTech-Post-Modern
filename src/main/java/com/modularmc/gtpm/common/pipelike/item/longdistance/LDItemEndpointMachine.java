package com.modularmc.gtpm.common.pipelike.item.longdistance;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.transfer.SidedResourceHandler;
import com.modularmc.gtpm.common.machine.storage.LongDistanceEndpointMachine;
import com.modularmc.gtpm.utils.GTTransferUtils;

import java.util.List;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jetbrains.annotations.Nullable;

public class LDItemEndpointMachine extends LongDistanceEndpointMachine {

    public LDItemEndpointMachine(BlockEntityCreationInfo info) {
        super(info, LDItemPipeType.INSTANCE);
    }

    @Override
    public @Nullable ResourceHandler<ItemResource> getItemHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        if (isRemote() || getIoType() != IO.IN || side != getFrontFacing()) {
            return null;
        }
        var endpoint = getLink();
        if (endpoint == null) {
            return null;
        }
        var target = GTTransferUtils.getAdjacentItemHandler(getLevel(), endpoint.getBlockPos(), endpoint.getOutputFacing());
        return target.map(itemResourceResourceHandler -> new SidedResourceHandler<>(List.of(itemResourceResourceHandler), IO.IN,
                resource -> true, resource -> false)).orElse(null);
    }
}
