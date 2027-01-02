package com.modularmc.gtpm.api.capability.compat;

import com.google.common.math.LongMath;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.IEnergyContainer;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public class EUToFEProvider implements IEnergyContainer {

    /**
     * Internally used FE Buffer so that a very large packet of EU is not partially destroyed
     * on the conversion to FE. This is hidden from the player, but ensures that no energy
     * is ever lost on conversion, no matter the voltage tier or FE storage abilities.
     */
    private long feBuffer;

    private final EnergyHandler energyStorage;

    public EUToFEProvider(EnergyHandler energyStorage) {
        this.energyStorage = energyStorage;
    }

    @Override
    public long acceptEnergyFromNetwork(Direction facing, long voltage, long amperage) {
        long packet = FeCompat.toFeLong(voltage, FeCompat.ratio(false));
        long available = LongMath.saturatedAdd(feBuffer, LongMath.saturatedMultiply(packet, amperage));
        long received = 0;
        try (var transaction = Transaction.openRoot()) {
            while (received < available) {
                int offered = MathUtils.saturatedCast(available - received);
                int accepted = energyStorage.insert(offered, transaction);
                received += accepted;
                if (accepted < offered) break;
            }
            transaction.commit();
        }
        if (received <= feBuffer) {
            feBuffer -= received;
            return 0;
        }

        // Only consume whole EU packets. The previous remainder is always sent first.
        long fresh = received - feBuffer;
        long remainder = fresh % packet;
        feBuffer = remainder == 0 ? 0 : packet - remainder;
        return Math.ceilDiv(fresh, packet);
    }

    @Override
    public long changeEnergy(long delta) {
        if (delta == 0) return 0;
        if (delta < 0) return -FeCompat.extractEu(energyStorage, -delta, null);
        return FeCompat.insertEu(energyStorage, delta, null);
    }

    @Override
    public long getEnergyCapacity() {
        return FeCompat.toEu(energyStorage.getCapacityAsLong(), FeCompat.ratio(false));
    }

    @Override
    public long getEnergyStored() {
        return FeCompat.toEu(energyStorage.getAmountAsLong(), FeCompat.ratio(false));
    }

    /** Allow a connection to probe insertion even if the receiver reports no spare capacity. */
    @Override
    public long getEnergyCanBeInserted() {
        return Math.max(1, getEnergyCapacity() - getEnergyStored());
    }

    @Override
    public long getInputAmperage() {
        return getInputVoltage() == 0 ? 0 : 2;
    }

    @Override
    public long getInputVoltage() {
        long maxInput;
        try (var transaction = Transaction.openRoot()) {
            maxInput = energyStorage.insert(Integer.MAX_VALUE, transaction);
        }

        if (maxInput == 0) return 0;
        return GTValues.V[GTUtil.getTierByVoltage(FeCompat.toEu(maxInput, FeCompat.ratio(false)))];
    }

    @Override
    public boolean inputsEnergy(Direction facing) {
        return getInputVoltage() != 0;
    }

    /**
     * Wrapped FE-consumers should not be able to output EU.
     */
    @Override
    public boolean outputsEnergy(Direction facing) {
        return false;
    }

    /**
     * Hide this BlockEntity EU-capability in TOP. Allows FE-machines to
     * "silently" accept EU without showing their charge in EU in TOP.
     * Let the machine display it in FE instead, however it chooses to.
     */
    @Override
    public boolean isOneProbeHidden() {
        return true;
    }
}
