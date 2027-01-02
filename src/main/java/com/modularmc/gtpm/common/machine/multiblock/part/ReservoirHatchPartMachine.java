package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import java.util.Collections;

public class ReservoirHatchPartMachine extends FluidHatchPartMachine {

    private InfiniteWaterTank waterTank;

    public static final int FLUID_AMOUNT = 2_000_000_000;

    public ReservoirHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, IO.IN, FLUID_AMOUNT, 1);
    }

    /** Reservoir definitions always reuse their compatible generic fluid hatch page. */

    /** Reuses the reservoir-compatible generic page for one controller UI opening. */

    //////////////////////////////////
    // ****** Initialization ****** //
    //////////////////////////////////

    @Override
    protected NotifiableFluidTank createTank(long initialCapacity, int slots) {
        this.waterTank = new InfiniteWaterTank(initialCapacity);
        // allow both importing and exporting from the tank
        return new NotifiableFluidTank(Collections.singletonList(waterTank), io, IO.BOTH);
    }

    //////////////////////////////////
    // ******** Fill Water ******** //
    //////////////////////////////////

    @Override
    protected void updateTankSubscription() {
        if (isWorkingEnabled() && !waterTank.isFull()) {
            autoIOSubs = subscribeServerTick(autoIOSubs, this::autoIO);
        } else if (autoIOSubs != null) {
            autoIOSubs.unsubscribe();
            autoIOSubs = null;
        }
    }

    @Override
    protected void autoIO() {
        // replace with refilling water tank
        if (getOffsetTimer() % 20 == 0) {
            waterTank.refillWater();
            updateTankSubscription();
        }
    }

    // By returning false here, we don't allow shift-clicking
    // with a screwdriver to swap the IO.
    @Override
    public boolean swapIO() {
        return false;
    }

    private static final class InfiniteWaterTank extends CustomFluidTank {

        private InfiniteWaterTank(long capacity) {
            super(capacity, stack -> false);
            refillWater();
        }

        private void refillWater() {
            if (!isFull()) set(0, FluidResource.of(Fluids.WATER), capacity);
        }

        private boolean isFull() {
            return getAmountAsLong(0) >= capacity;
        }

        @Override
        public Codec<CustomFluidTank> codec() {
            return MapCodec.<CustomFluidTank>unit(this).codec();
        }
    }
}
