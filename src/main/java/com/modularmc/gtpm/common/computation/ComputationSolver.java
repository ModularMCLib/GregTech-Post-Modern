package com.modularmc.gtpm.common.computation;

import com.modularmc.gtpm.api.computation.ComputationConsumer;
import com.modularmc.gtpm.api.computation.ComputationPort;
import com.modularmc.gtpm.api.computation.ComputationProducer;

import com.modularmc.mmclutils.utils.MathUtils;

import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** A stable set of endpoints for one connected network. Only topology changes rebuild the arrays. */
@NullMarked
public final class ComputationSolver {

    private final ComputationProducer[] producers;
    private final ComputationConsumer[] consumers;
    private final long[] offers;

    @Getter
    private long totalOfferedCWUt;
    @Getter
    private long allocatedCWUt;
    @Getter
    private long spareCWUt;
    private long startBudget;

    public ComputationSolver(List<? extends ComputationPort> ports) {
        var sources = new ReferenceLinkedOpenHashSet<ComputationProducer>();
        var sinks = new ReferenceLinkedOpenHashSet<ComputationConsumer>();
        for (var port : ports) {
            port.getComputationProducer().ifPresent(sources::add);
            port.getComputationConsumer().ifPresent(sinks::add);
        }
        producers = sources.toArray(ComputationProducer[]::new);
        consumers = sinks.toArray(ComputationConsumer[]::new);
        offers = new long[producers.length];
    }

    /** First fund complete job minima, then spend the remainder on accelerated work. */
    public void solve() {
        long total = 0;
        for (int i = 0; i < producers.length; i++) {
            offers[i] = producers[i].getOfferedCWUt();
            total = MathUtils.saturatedAddNonNegative(total, offers[i]);
        }

        long remaining = total;
        for (var consumer : consumers) remaining -= consumer.allocateMinimum(remaining);
        // New jobs can reclaim optional acceleration on the next solve.
        boolean wake = remaining > startBudget;
        startBudget = remaining;
        for (var consumer : consumers) {
            if (remaining == 0) break;
            remaining -= consumer.allocateExtra(remaining);
        }

        totalOfferedCWUt = total;
        spareCWUt = remaining;
        allocatedCWUt = total - remaining;
        long used = allocatedCWUt;
        for (int i = 0; i < producers.length; i++) {
            long allocated = Math.min(offers[i], used);
            offers[i] -= allocated;
            producers[i].applyProducedCWUt(allocated);
            used -= allocated;
        }
        if (wake) {
            for (var consumer : consumers) consumer.onComputationChanged();
        }
    }

    /** External capability draws spend only unassigned offers and never claim a running job's grant. */
    public long requestCWUt(long amount, boolean simulate) {
        long drawn = Math.min(Math.max(0, amount), Math.min(spareCWUt, startBudget));
        if (simulate || drawn == 0) return drawn;
        startBudget -= drawn;
        spareCWUt -= drawn;
        allocatedCWUt += drawn;
        long remaining = drawn;
        for (int i = 0; i < producers.length && remaining > 0; i++) {
            long debit = Math.min(offers[i], remaining);
            if (debit == 0) continue;
            offers[i] -= debit;
            producers[i].applyProducedCWUt(debit);
            remaining -= debit;
        }
        return drawn;
    }

    public boolean canStart(long amount, boolean simulate) {
        if (amount > startBudget) return false;
        if (!simulate) startBudget -= amount;
        return true;
    }
}
