package com.modularmc.gtpm.common.machine.multiblock.electric.monitor;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.trait.work.WorkProgram;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

/** The monitor pays once per active tick and refreshes its modules at the end of each tier-dependent cycle. */
@NullMarked
public enum CentralMonitorProgram implements WorkProgram<CentralMonitorMachine> {

    INSTANCE;

    private static final int BASE_INTERVAL = 8 * 20;
    private static final Component LOW_POWER = Component.translatable("gtpm.multiblock.not_enough_energy");

    @Override
    public int duration(CentralMonitorMachine machine) {
        return Math.max(1, BASE_INTERVAL >> Math.clamp(machine.getTier() - 1, 0, GTValues.MAX));
    }

    @Override
    public Step step(CentralMonitorMachine machine, int progress, int duration) {
        var energy = machine.getFormedEnergyContainer();
        long cost = GTValues.VA[Math.clamp(machine.getTier(), GTValues.ULV, GTValues.MAX)];
        if (energy == null || energy.getEnergyStored() < cost) return Step.WAIT;
        if (energy.removeEnergy(cost) != cost) throw new IllegalStateException("Incomplete monitor energy debit");
        if (progress + 1 < duration) return Step.ADVANCE;
        machine.tick();
        return Step.COMPLETE;
    }

    @Override
    public int waitingProgress(CentralMonitorMachine machine, int progress) {
        return Math.max(progress - 2, 1);
    }

    @Override
    public Component waitingReason(CentralMonitorMachine machine) {
        return LOW_POWER;
    }
}
