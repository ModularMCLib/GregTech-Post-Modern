package com.modularmc.gtpm.common.pipelike.optical;

import com.modularmc.gtpm.api.capability.IDataAccessMachine;
import com.modularmc.gtpm.api.capability.IOpticalComputationProvider;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.blockentity.OpticalPipeBlockEntity;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** A cached sided capability follows the live route, including after a cable is split or reconnected. */
@NullMarked
public record OpticalNetHandler(OpticalPipeBlockEntity pipe, Direction side)
        implements IDataAccessMachine, IOpticalComputationProvider {

    private @Nullable OpticalRoutePath route() {
        if (pipe.isRemoved() || !pipe.isConnected(side)) return null;
        var net = pipe.getOpticalPipeNet();
        return net == null ? null : net.getNetData(pipe.getBlockPos(), side);
    }

    @Override
    public boolean isRecipeAvailable(GTRecipeType type, ResourceLocation id) {
        var path = route();
        var hatch = path == null ? null : path.getDataHatch();
        if (hatch == null || !hatch.isTransmitter() || !hatch.isRecipeAvailable(type, id)) return false;
        pipe.getOpticalPipeNet().indicateActivity();
        return true;
    }

    @Override
    public void notifyListeners() {
        if (pipe.getLevel() instanceof ServerLevel level) LevelOpticalPipeNet.getOrCreate(level).invalidateResearch();
    }

    private @Nullable IOpticalComputationProvider endpoint() {
        var path = route();
        return path == null ? null : path.getComputationHatch();
    }

    @Override
    public long requestCWUt(long amount, boolean simulate) {
        var provider = endpoint();
        if (provider == null) return 0;
        long drawn = provider.requestCWUt(amount, simulate);
        if (!simulate && drawn > 0) pipe.getOpticalPipeNet().indicateActivity();
        return drawn;
    }

    @Override
    public long getMaxCWUt() {
        var provider = endpoint();
        return provider == null ? 0 : provider.getMaxCWUt();
    }

    @Override
    public boolean canBridge() {
        var provider = endpoint();
        return provider != null && provider.canBridge();
    }
}
