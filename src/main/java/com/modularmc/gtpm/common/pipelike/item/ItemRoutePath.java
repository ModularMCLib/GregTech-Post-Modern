package com.modularmc.gtpm.common.pipelike.item;

import com.modularmc.gtpm.api.data.chemical.material.properties.ItemPipeProperties;
import com.modularmc.gtpm.api.pipenet.IRoutePath;
import com.modularmc.gtpm.common.blockentity.ItemPipeBlockEntity;
import com.modularmc.gtpm.utils.FacingPos;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public class ItemRoutePath implements IRoutePath<ResourceHandler<ItemResource>> {

    @Getter
    private final ItemPipeBlockEntity targetPipe;
    @NotNull
    @Getter
    private final Direction targetFacing;
    @Getter
    private final int distance;
    @Getter
    private final ItemPipeProperties properties;
    private final Predicate<ItemStack> filters;
    @Getter
    private final boolean restrictive;

    public ItemRoutePath(ItemPipeBlockEntity targetPipe, @NotNull Direction facing, int distance,
                         ItemPipeProperties properties, boolean restrictive,
                         List<Predicate<ItemStack>> filters) {
        this.targetPipe = targetPipe;
        this.targetFacing = facing;
        this.distance = distance;
        this.properties = properties;
        this.restrictive = restrictive;
        this.filters = stack -> {
            for (Predicate<ItemStack> filter : filters)
                if (!filter.test(stack)) return false;
            return true;
        };
    }

    @Override
    public @NotNull BlockPos getTargetPipePos() {
        return targetPipe.getBlockPos();
    }

    @Override
    public @Nullable ResourceHandler<ItemResource> getHandler(Level world) {
        return GTTransferUtils.getAdjacentItemHandler(world, getTargetPipePos(), targetFacing).orElse(null);
    }

    public boolean matchesFilters(ItemStack stack) {
        return filters.test(stack);
    }

    public FacingPos toFacingPos() {
        return new FacingPos(getTargetPipePos(), targetFacing);
    }
}
