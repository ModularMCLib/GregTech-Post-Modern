package com.modularmc.gtpm.api.multiblock.autobuild.plan;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.MultiblockState;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import org.jspecify.annotations.NullMarked;

/**
 * Observes individual world positions on the level thread. No count reservations or formation callbacks are
 * committed, so a partially built machine can be dismantled. One instance owns one structure's read tracker.
 */
@NullMarked
public final class StructureCellMatcher implements AutoCloseable {

    private final MultiblockState state;
    private final Direction front;
    private final Direction up;
    private final boolean flipped;

    public StructureCellMatcher(MultiblockControllerMachine controller, String name, boolean flipped) {
        state = new MultiblockState(controller.getLevel(), controller.getBlockPos(), name);
        state.clean();
        state.setNeededFlip(flipped);
        front = controller.getFrontFacing();
        up = controller.getUpwardsFacing();
        this.flipped = flipped;
    }

    public boolean matches(BlockPos pos, PatternPredicate predicate) {
        if (predicate.isAny() || predicate.isAir() || pos.equals(state.controllerPos) ||
                !state.update(pos, predicate) || state.getBlockState().isAir())
            return false;
        state.io = IO.BOTH;
        if (!predicate.observePosition(state).matched()) return false;
        var direction = predicate.getDirection(state, front, up, flipped);
        return direction == null || MultiBlockPattern.matchesDirectionalState(state.getBlockState(), direction);
    }

    @Override
    public void close() {
        state.closeReadTracking();
    }
}
