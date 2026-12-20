package com.modularmc.gtpm.common.pipelike.optical;

import com.modularmc.gtpm.api.capability.IDataAccessMachine;
import com.modularmc.gtpm.api.capability.IOpticalDataAccessHatch;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.blockentity.OpticalPipeBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class OpticalNetHandler implements IDataAccessMachine {

    private final OpticalPipeBlockEntity pipe;
    private final Level world;
    private final Direction facing;

    @Getter
    private OpticalPipeNet net;

    public OpticalNetHandler(OpticalPipeNet net, @NotNull OpticalPipeBlockEntity pipe, @Nullable Direction facing) {
        this.net = net;
        this.pipe = pipe;
        this.facing = facing;
        this.world = pipe.getLevel();
    }

    public void updateNetwork(OpticalPipeNet net) {
        this.net = net;
    }

    @Override
    public boolean isRecipeAvailable(@NotNull GTRecipeType recipeType, @NotNull ResourceLocation recipeId) {
        boolean isAvailable = traverseRecipeAvailable(recipeType, recipeId);
        if (isAvailable) setPipesActive();
        return isAvailable;
    }

    @Override
    public void notifyListeners() {
        IOpticalDataAccessHatch hatch = getDataHatch();
        if (hatch != null && !hatch.isTransmitter()) {
            hatch.notifyListeners();
        }
    }

    private void setPipesActive() {
        for (BlockPos pos : net.getAllNodes().keySet()) {
            if (world.getBlockEntity(pos) instanceof OpticalPipeBlockEntity opticalPipe) {
                opticalPipe.setActive(true, 100);
            }
        }
    }

    private boolean isNetInvalidForTraversal() {
        return net == null || pipe == null || pipe.isRemoved();
    }

    private boolean traverseRecipeAvailable(@NotNull GTRecipeType recipeType, @NotNull ResourceLocation recipeId) {
        IOpticalDataAccessHatch hatch = getDataHatch();
        return hatch != null && hatch.isTransmitter() && hatch.isRecipeAvailable(recipeType, recipeId);
    }

    @Nullable
    private IOpticalDataAccessHatch getDataHatch() {
        if (isNetInvalidForTraversal()) return null;

        OpticalRoutePath routePath = net.getNetData(pipe.getBlockPos(), facing);
        if (routePath == null) return null;

        return routePath.getDataHatch();
    }
}
