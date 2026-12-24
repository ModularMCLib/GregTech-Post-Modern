package com.modularmc.gtpm.integration.ae2.machine.trait;

import com.modularmc.gtpm.GTPM;

import net.minecraft.world.level.Level;

import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

/** One asynchronous AE calculation per part. Jobs deliver to the network, from which normal inputs refill. */
public final class MEStockRequests {

    private final Object2LongOpenHashMap<AEKey> deficits = new Object2LongOpenHashMap<>();
    private @Nullable Future<ICraftingPlan> planning;
    private @Nullable ICraftingService service;
    private @Nullable AEKey key;
    private int next;

    public void add(AEKey key, long amount) {
        deficits.addTo(key, amount);
    }

    public void cancel() {
        deficits.clear();
        cancelPlan();
    }

    private void cancelPlan() {
        if (planning != null) planning.cancel(true);
        planning = null;
        service = null;
        key = null;
    }

    public void update(Level level, ICraftingService crafting, IActionSource source) {
        try {
            plan(level, crafting, source);
        } finally {
            deficits.clear();
        }
    }

    private void plan(Level level, ICraftingService crafting, IActionSource source) {
        if (planning != null) {
            if (service != crafting || deficits.getLong(key) <= 0 || crafting.isRequesting(key)) {
                cancelPlan();
            } else if (!planning.isDone()) {
                return;
            } else {
                try {
                    if (planning.isCancelled()) return;
                    var plan = planning.get();
                    if (!plan.simulation() && key.equals(plan.finalOutput().what()) &&
                            plan.finalOutput().amount() <= deficits.getLong(key)) {
                        crafting.submitJob(plan, null, null, false, source);
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException failure) {
                    GTPM.LOGGER.warn("AE crafting calculation failed for {}", key, failure.getCause());
                } finally {
                    cancelPlan();
                }
                return;
            }
        }
        if (deficits.isEmpty()) return;
        int start = Math.floorMod(next, deficits.size());
        for (int round = 0; round < 2; round++) {
            int i = 0;
            for (var entry : deficits.object2LongEntrySet()) {
                if (round == 0 ? i++ < start : i++ >= start) continue;
                var candidate = entry.getKey();
                if (entry.getLongValue() <= 0 || crafting.isRequesting(candidate) || !crafting.isCraftable(candidate))
                    continue;
                service = crafting;
                key = candidate;
                next = i;
                planning = crafting.beginCraftingCalculation(level, () -> source, key, entry.getLongValue(),
                        CalculationStrategy.CRAFT_LESS);
                return;
            }
        }
    }
}
