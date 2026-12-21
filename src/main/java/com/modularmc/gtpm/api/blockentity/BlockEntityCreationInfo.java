package com.modularmc.gtpm.api.blockentity;

import com.modularmc.gtpm.api.block.MetaMachineBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public record BlockEntityCreationInfo(BlockEntityType<?> type, BlockPos pos, BlockState state) {

    /** Registered tier for machine constructors that need it before calling super. */
    public int machineTier() {
        return ((MetaMachineBlock) state.getBlock()).getDefinition().getTier();
    }
}
