package com.modularmc.gtpm.api.capability.compat;

import com.google.common.math.LongMath;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

public class FeCompat {

    /**
     * Conversion ratio used by energy converters
     */
    public static int ratio(boolean feToEu) {
        return feToEu ? GTPMConfigHolder.INSTANCE.compat.energy.feToEuRatio :
                GTPMConfigHolder.INSTANCE.compat.energy.euToFeRatio;
    }

    /**
     * Converts eu to fe, using specified ratio, and returns as a long.
     * Can be used for overflow protection.
     *
     * @return fe
     */
    public static long toFeLong(long eu, int ratio) {
        return LongMath.saturatedMultiply(eu, ratio);
    }

    /**
     * Converts fe to eu, using specified ratio
     *
     * @return eu
     */
    public static long toEu(long fe, int ratio) {
        return fe / ratio;
    }

    /** Transfer whole EU at the output ratio. A null parent commits immediately. */
    public static long insertEu(EnergyHandler storage, long amount, @Nullable TransactionContext parent) {
        return transfer(storage, amount, true, parent);
    }

    /** Return the amount withdrawn in whole EU, leaving fractional units in the source. */
    public static long extractEu(EnergyHandler storage, long amount, @Nullable TransactionContext parent) {
        return transfer(storage, amount, false, parent);
    }

    private static long transfer(EnergyHandler storage, long amount, boolean insert, @Nullable TransactionContext parent) {
        int ratio = ratio(false);
        long moved = 0;
        while (moved < amount) {
            int requested = (int) Math.min(amount - moved, Integer.MAX_VALUE / ratio) * ratio;
            int transferred;
            try (var transaction = Transaction.open(parent)) {
                transferred = insert ? storage.insert(requested, transaction) : storage.extract(requested, transaction);
                if (transferred % ratio == 0) transaction.commit();
            }
            if (transferred % ratio != 0) {
                int whole = transferred - transferred % ratio;
                if (whole == 0) break;
                try (var transaction = Transaction.open(parent)) {
                    int actual = insert ? storage.insert(whole, transaction) : storage.extract(whole, transaction);
                    if (actual != whole) break;
                    transaction.commit();
                }
            }
            moved += transferred / ratio;
            if (transferred < requested) break;
        }
        return moved;
    }
}
