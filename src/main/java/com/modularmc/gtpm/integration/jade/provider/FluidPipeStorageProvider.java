package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.blockentity.FluidPipeBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.*;
import snownee.jade.util.JadeForgeUtils;

import java.util.List;

public enum FluidPipeStorageProvider implements IServerExtensionProvider<FluidView.Data>,
        IClientExtensionProvider<FluidView.Data, FluidView> {

    INSTANCE;

    @Override
    public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor,
                                                            List<ViewGroup<FluidView.Data>> groups) {
        return ClientViewGroup.map(groups, FluidView::readDefault, (group, clientGroup) -> {
            if (group.id != null) {
                clientGroup.title = Component.literal(group.id);
            }
            // clientGroup.bgColor = 0x55666666;
        });
    }

    @Override
    public List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
        List<ViewGroup<FluidView.Data>> tanks = new ObjectArrayList<>();
        if (!(accessor.getTarget() instanceof FluidPipeBlockEntity pipe)) {
            return tanks;
        }

        for (var tank : pipe.getFluidTanks()) {
            var resource = tank.getResource(0);
            if (resource.isEmpty()) continue;
            var fluid = JadeForgeUtils.fromFluidResource(resource, tank.getAmountAsLong(0));
            tanks.add(new ViewGroup<>(List.of(new FluidView.Data(fluid, tank.getCapacityAsLong(0, resource)))));
        }
        return tanks;
    }

    @Override
    public boolean shouldRequestData(Accessor<?> accessor) {
        if (!(accessor.getHitResult() instanceof BlockHitResult blockHitResult) ||
                blockHitResult.getType() != HitResult.Type.BLOCK) {
            return false;
        }

        BlockEntity be = accessor.getLevel().getBlockEntity(blockHitResult.getBlockPos());
        return be instanceof FluidPipeBlockEntity;
    }

    @Override
    public Identifier getUid() {
        return GTPM.id("fluid_storage");
    }
}
