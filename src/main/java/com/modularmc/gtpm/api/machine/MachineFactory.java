package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** Carries a machine family's static description alongside its constructor, without creating a preview machine. */
@NullMarked
public record MachineFactory(Function<BlockEntityCreationInfo, MetaMachine> constructor, OverclockingLogic overclock,
                             TipSpec tips)
        implements Function<BlockEntityCreationInfo, MetaMachine> {

    public MachineFactory(Function<BlockEntityCreationInfo, MetaMachine> constructor, OverclockingLogic overclock) {
        this(constructor, overclock, TipSpec.EMPTY);
    }

    @Override
    public MetaMachine apply(BlockEntityCreationInfo info) {
        return constructor.apply(info);
    }

    /** Subclasses that only change their ports or display can reuse the same processing description. */
    public MachineFactory withConstructor(Function<BlockEntityCreationInfo, MetaMachine> create) {
        return new MachineFactory(create, overclock, tips);
    }
}
